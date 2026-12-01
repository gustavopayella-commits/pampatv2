import Catalog "../types/catalog";
import Common "../types/common";
import CatalogLib "../lib/catalog";
import Epg "../types/epg";
import OutCall "mo:caffeineai-http-outcalls/outcall";
import List "mo:core/List";
import Nat "mo:core/Nat";
import Text "mo:core/Text";
import Time "mo:core/Time";

mixin (
  state : Catalog.CatalogState,
  epgState : Epg.EpgState,
  transform : OutCall.Transform,
) {
  // ── Public queries (no PIN) ────────────────────────────────────────────────

  public query func getCatalogSummary() : async Catalog.CatalogSummary {
    CatalogLib.buildSummary(state);
  };

  // All lists (credential-free projection).
  public query func listPlaylists() : async [Catalog.ListInfo] {
    state.lists.map(func(l) = CatalogLib.toListInfo(l));
  };

  // Categories, optionally filtered by list.
  public query func listCategories(listId : ?Catalog.ListId) : async [Catalog.Category] {
    switch (listId) {
      case (?lid) state.categories.filter(func(c) = c.listId == lid);
      case null state.categories;
    };
  };

  // Channels, optionally filtered by category and/or list.
  public query func listChannels(categoryId : ?Catalog.CategoryId, listId : ?Catalog.ListId) : async [Catalog.Channel] {
    state.channels.filter(func(c) {
      let catOk = switch (categoryId) { case (?cid) c.categoryId == cid; case null true };
      let listOk = switch (listId) { case (?lid) c.listId == lid; case null true };
      catOk and listOk;
    });
  };

  public query func getChannel(id : Catalog.ChannelId) : async ?Catalog.Channel {
    state.channels.find(func(c) = c.id == id);
  };

  // Verify the administrator PIN without changing catalog state.
  // This is a query so the admin gate never downloads or writes a playlist.
  public query func verifyAdminPin(pin : Text) : async Catalog.PinResult {
    if (CatalogLib.verifyPin(state.adminPinHash, pin)) {
      #ok;
    } else {
      #err(#invalidPin);
    };
  };

  // ── Admin mutations (PIN first) ────────────────────────────────────────────

  // Create or update the #m3uUrl list (reuses list id 0 when present).
  public func savePlaylist(pin : Text, config : Catalog.PlaylistConfig) : async Catalog.AdminResult {
    if (not CatalogLib.verifyPin(state.adminPinHash, pin)) {
      return #err(#invalidPin);
    };
    let url = config.playlistUrl.trim(#predicate(func c = c == ' '));
    if (not (url.startsWith(#text "http://") or url.startsWith(#text "https://"))) {
      return #err(#invalidUrl("La URL debe empezar por http:// o https://"));
    };

    let response = try {
      await OutCall.httpRequest({
        url;
        method = #get;
        headers = [];
        body = null;
        maxResponseBytes = Common.maxPlaylistBytes;
        transform;
      });
    } catch (_) {
      return #err(#downloadFailed("No se pudo descargar la lista"));
    };

    if (response.status < 200 or response.status >= 300) {
      return #err(#downloadFailed("El servidor respondió con estado " # response.status.toText()));
    };
    if (response.body.size() > Common.maxPlaylistBytes.toNat()) {
      return #err(#tooLarge("La lista supera el tamaño máximo permitido"));
    };
    let body = switch (response.body.decodeUtf8()) {
      case (?t) t;
      case null return #err(#parseFailed("La lista no es texto UTF-8 válido"));
    };

    switch (CatalogLib.parsePlaylist(body, config)) {
      case (#err e) #err(e);
      case (#ok parsed) {
        // Reuse list id 0 when it exists, else allocate a new id.
        let listId : Catalog.ListId = switch (state.lists.find(func(l) = l.id == 0)) {
          case (?_) 0;
          case null {
            if (state.lists.size() >= Common.maxLists) {
              return #err(#tooManyLists(Common.maxLists));
            };
            let id = state.nextListId;
            state.nextListId := id + 1;
            id;
          };
        };

        // Re-tag parsed channels/categories with the target list id.
        let channels = parsed.channels.map(func(c) {
          { c with id = CatalogLib.channelIdFor(listId, c.id); listId };
        });
        let categories = parsed.categories.map(func(c) {
          { c with id = CatalogLib.categoryIdFor(listId, c.id); listId };
        });

        // Replace this list's channels/categories, keep other lists intact.
        state.channels := state.channels.filter(func(c) = c.listId != listId).concat(channels);
        state.categories := state.categories.filter(func(c) = c.listId != listId).concat(categories);

        let now = Time.now();
        let newList : Catalog.PlaylistList = {
          id = listId;
          name = config.playlistName;
          kind = #m3uUrl;
          channelCount = channels.size();
          categoryCount = categories.size();
          lastUpdated = ?now;
          serverUrl = "";
          status = #ready;
          lastError = null;
        };
        state.lists := state.lists.filter(func(l) = l.id != listId).concat([newList]);

        state.guideUrl := config.guideUrl;
        state.defaultUserAgent := config.defaultUserAgent;
        state.defaultReferrer := config.defaultReferrer;

        // Best-effort guide refresh when a guide URL is configured.
        switch (config.guideUrl) {
          case (?g) {
            if (g != "") {
              ignore await CatalogLib.downloadGuide(g, epgState, transform);
            };
          };
          case null {};
        };

        #ok(CatalogLib.buildSummary(state));
      };
    };
  };

  // Add a list from browser-parsed M3U channels.
  public func addM3uList(
    pin : Text,
    name : Text,
    channels : [Catalog.ParsedChannel],
    guideUrl : ?Text,
    defaultUserAgent : ?Text,
    defaultReferrer : ?Text,
  ) : async Catalog.ListResult {
    if (not CatalogLib.verifyPin(state.adminPinHash, pin)) {
      return #err(#invalidPin);
    };
    switch (CatalogLib.validateParsedChannels(channels)) {
      case (?e) return #err(e);
      case null {};
    };
    if (channels.size() > Common.maxChannelsPerList) {
      return #err(#tooLarge("La lista supera el máximo de " # Common.maxChannelsPerList.toText() # " canales"));
    };
    if (state.lists.size() >= Common.maxLists) {
      return #err(#tooManyLists(Common.maxLists));
    };

    let listId = state.nextListId;
    state.nextListId := listId + 1;

    let built = CatalogLib.buildFromParsed(listId, channels, defaultUserAgent, defaultReferrer);
    state.channels := state.channels.concat(built.channels);
    state.categories := state.categories.concat(built.categories);

    let now = Time.now();
    let newList : Catalog.PlaylistList = {
      id = listId;
      name = if (name == "") "Lista M3U" else name;
      kind = #m3uFile;
      channelCount = built.channels.size();
      categoryCount = built.categories.size();
      lastUpdated = ?now;
      serverUrl = "";
      status = #ready;
      lastError = null;
    };
    state.lists := state.lists.concat([newList]);

    switch (guideUrl) {
      case (?g) {
        if (g != "") {
          state.guideUrl := ?g;
          ignore await CatalogLib.downloadGuide(g, epgState, transform);
        };
      };
      case null {};
    };

    #ok(CatalogLib.toListInfo(newList));
  };

  // Delete a list and all its channels/categories.
  public func deleteList(pin : Text, listId : Catalog.ListId) : async Catalog.PinResult {
    if (not CatalogLib.verifyPin(state.adminPinHash, pin)) {
      return #err(#invalidPin);
    };
    switch (state.lists.find(func(l) = l.id == listId)) {
      case null return #err(#listNotFound(listId));
      case (?_) {};
    };
    state.lists := state.lists.filter(func(l) = l.id != listId);
    state.channels := state.channels.filter(func(c) = c.listId != listId);
    state.categories := state.categories.filter(func(c) = c.listId != listId);
    #ok;
  };

  // Change the stored admin PIN.
  public func changePin(currentPin : Text, newPin : Text) : async Catalog.PinResult {
    if (not CatalogLib.verifyPin(state.adminPinHash, currentPin)) {
      return #err(#invalidPin);
    };
    if (newPin.size() < 4) {
      return #err(#parseFailed("El PIN debe tener al menos 4 caracteres"));
    };
    state.adminPinHash := CatalogLib.hashPin(newPin);
    #ok;
  };
};
