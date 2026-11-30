import Catalog "../types/catalog";
import Common "../types/common";
import CatalogLib "../lib/catalog";
import XtreamLib "../lib/xtream";
import OutCall "mo:caffeineai-http-outcalls/outcall";
import Map "mo:core/Map";
import Nat "mo:core/Nat";
import Text "mo:core/Text";
import Time "mo:core/Time";

mixin (
  state : Catalog.CatalogState,
  xtreamCredentials : Map.Map<Catalog.ListId, Catalog.XtreamCredentials>,
  transform : OutCall.Transform,
) {
  // Add an Xtream Codes server as a new list. PIN first; credentials are stored
  // privately and never returned.
  public func addXtreamList(
    pin : Text,
    name : Text,
    serverUrl : Text,
    username : Text,
    password : Text,
  ) : async Catalog.ListResult {
    if (not CatalogLib.verifyPin(state.adminPinHash, pin)) {
      return #err(#invalidPin);
    };
    let url = serverUrl.trim(#predicate(func c = c == ' '));
    if (not XtreamLib.isHttpUrl(url)) {
      return #err(#invalidXtreamUrl("La URL del servidor debe empezar por http:// o https://"));
    };
    if (username == "" or password == "") {
      return #err(#xtreamAuthFailed("Usuario y contraseña son obligatorios"));
    };
    if (state.lists.size() >= Common.maxLists) {
      return #err(#tooManyLists(Common.maxLists));
    };

    let fetched = await XtreamLib.fetchChannels(
      0, // placeholder list id; real id assigned below
      url,
      username,
      password,
      state.defaultUserAgent,
      state.defaultReferrer,
      transform,
    );
    let data = switch (fetched) {
      case (#err e) return #err(e);
      case (#ok d) d;
    };

    let listId = state.nextListId;
    state.nextListId := listId + 1;

    // Re-tag with the real list id.
    let channels = data.channels.map(func(c) {
      { c with id = CatalogLib.channelIdFor(listId, c.id); listId };
    });
    let categories = data.categories.map(func(c) {
      { c with id = CatalogLib.categoryIdFor(listId, c.id); listId };
    });

    state.channels := state.channels.concat(channels);
    state.categories := state.categories.concat(categories);

    let now = Time.now();
    let newList : Catalog.PlaylistList = {
      id = listId;
      name = if (name == "") "Xtream" else name;
      kind = #xtream;
      channelCount = channels.size();
      categoryCount = categories.size();
      lastUpdated = ?now;
      serverUrl = url;
      status = #ready;
      lastError = null;
    };
    state.lists := state.lists.concat([newList]);
    xtreamCredentials.add(listId, { serverUrl = url; username; password });

    #ok(CatalogLib.toListInfo(newList));
  };

  // Re-fetch an Xtream list's channels. PIN first.
  public func refreshXtreamList(pin : Text, listId : Catalog.ListId) : async Catalog.ListResult {
    if (not CatalogLib.verifyPin(state.adminPinHash, pin)) {
      return #err(#invalidPin);
    };
    let list = switch (state.lists.find(func(l) = l.id == listId)) {
      case (?l) l;
      case null return #err(#listNotFound(listId));
    };
    let creds = switch (xtreamCredentials.get(listId)) {
      case (?c) c;
      case null return #err(#listNotFound(listId));
    };

    let fetched = await XtreamLib.fetchChannels(
      listId,
      creds.serverUrl,
      creds.username,
      creds.password,
      state.defaultUserAgent,
      state.defaultReferrer,
      transform,
    );

    switch (fetched) {
      case (#err e) {
        // Mark the list as errored, keep existing channels.
        let failed : Catalog.PlaylistList = {
          list with status = #error; lastError = ?errorText(e);
        };
        state.lists := state.lists.map(func(l) = if (l.id == listId) failed else l);
        #err(e);
      };
      case (#ok data) {
        state.channels := state.channels.filter(func(c) = c.listId != listId).concat(data.channels);
        state.categories := state.categories.filter(func(c) = c.listId != listId).concat(data.categories);
        let now = Time.now();
        let updated : Catalog.PlaylistList = {
          list with
          channelCount = data.channels.size();
          categoryCount = data.categories.size();
          lastUpdated = ?now;
          status = #ready;
          lastError = null;
        };
        state.lists := state.lists.map(func(l) = if (l.id == listId) updated else l);
        #ok(CatalogLib.toListInfo(updated));
      };
    };
  };

  func errorText(e : Catalog.AdminError) : Text {
    switch (e) {
      case (#invalidPin) "PIN inválido";
      case (#invalidUrl(t)) t;
      case (#downloadFailed(t)) t;
      case (#parseFailed(t)) t;
      case (#tooLarge(t)) t;
      case (#emptyPlaylist) "La lista está vacía";
      case (#invalidM3uContent(t)) t;
      case (#invalidXtreamUrl(t)) t;
      case (#xtreamAuthFailed(t)) t;
      case (#xtreamUnreachable(t)) t;
      case (#listNotFound(_)) "Lista no encontrada";
      case (#tooManyLists(_)) "Demasiadas listas";
    };
  };
};
