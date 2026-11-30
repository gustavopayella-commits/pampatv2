import Common "../types/common";
import Catalog "../types/catalog";
import Epg "../types/epg";
import EpgLib "epg";
import OutCall "mo:caffeineai-http-outcalls/outcall";
import List "mo:core/List";
import Nat "mo:core/Nat";
import Nat32 "mo:core/Nat32";
import Nat64 "mo:core/Nat64";
import Text "mo:core/Text";
import Time "mo:core/Time";

module {
  public type Channel = Catalog.Channel;
  public type Category = Catalog.Category;
  public type CatalogSummary = Catalog.CatalogSummary;
  public type PlaylistConfig = Catalog.PlaylistConfig;
  public type AdminResult = Catalog.AdminResult;
  public type PinResult = Catalog.PinResult;
  public type CatalogState = Catalog.CatalogState;
  public type EpgState = Epg.EpgState;
  public type EpgStatus = Epg.EpgStatus;
  public type ParsedChannel = Catalog.ParsedChannel;
  public type PlaylistList = Catalog.PlaylistList;
  public type ListInfo = Catalog.ListInfo;
  public type ListKind = Catalog.ListKind;
  public type ListStatus = Catalog.ListStatus;
  public type ListId = Catalog.ListId;
  public type AdminError = Catalog.AdminError;
  public type Timestamp = Common.Timestamp;

  // Parsed playlist payload returned to the caller for persistence.
  public type ParsedPlaylist = {
    channels : [Channel];
    categories : [Category];
  };

  public type ParseResult = {
    #ok : ParsedPlaylist;
    #err : Catalog.AdminError;
  };

  let uncategorizedName = "Sin categoría";

  // ── PIN hashing ────────────────────────────────────────────────────────────
  // FNV-1a 32-bit over the UTF-8 bytes, rendered as decimal. Only the hash is stored.
  func hashText(text : Text) : Text {
    var h : Nat32 = 2_166_136_261;
    for (b in text.encodeUtf8().toArray().values()) {
      h := h ^ b.toNat32();
      h := h *% 16_777_619;
    };
    h.toText();
  };

  public func hashPin(pin : Text) : Text {
    hashText(pin);
  };

  // Verify the supplied PIN against the stored PIN hash.
  public func verifyPin(storedPinHash : Text, suppliedPin : Text) : Bool {
    hashPin(suppliedPin) == storedPinHash;
  };

  // ── M3U parsing ────────────────────────────────────────────────────────────

  // Extract the value of `key="value"` from an #EXTINF attribute string.
  func attr(line : Text, key : Text) : ?Text {
    let needle = key # "=\"";
    let parts = line.split(#text needle).toArray();
    if (parts.size() < 2) return null;
    let rest = parts[1];
    let end = rest.split(#char '\"').toArray();
    if (end.size() < 2) return null;
    ?end[0];
  };

  // Extract the value after `prefix` on an #EXTVLCOPT line.
  func optValue(line : Text, prefix : Text) : ?Text {
    if (not line.startsWith(#text prefix)) return null;
    let rest = line.split(#text prefix).toArray();
    if (rest.size() < 2) return null;
    ?rest[1].trim(#predicate(func c = c == ' '));
  };

  func isHttpUrl(url : Text) : Bool {
    url.startsWith(#text "http://") or url.startsWith(#text "https://");
  };

  // Parse an M3U playlist body into channels and categories.
  // Applies per-channel #EXTVLCOPT headers, falling back to playlist defaults.
  public func parsePlaylist(body : Text, config : PlaylistConfig) : ParseResult {
    let defaultUa = config.defaultUserAgent ?? Common.defaultUserAgent;
    let defaultRef = config.defaultReferrer ?? Common.defaultReferrer;

    let channels = List.empty<Channel>();
    let categoryNames = List.empty<Text>();
    let categoryIds = List.empty<Nat>();

    // Pending #EXTINF state for the channel whose URL line comes next.
    var pendingName : ?Text = null;
    var pendingTvgId : Text = "";
    var pendingLogo : Text = "";
    var pendingGroup : Text = "";
    var pendingUa : ?Text = null;
    var pendingRef : ?Text = null;

    func categoryIdFor(name : Text) : Nat {
      switch (categoryNames.findIndex(func n = n == name)) {
        case (?i) categoryIds.at(i);
        case null {
          let id = categoryIds.size();
          categoryNames.add(name);
          categoryIds.add(id);
          id;
        };
      };
    };

    label lines for (rawLine in body.split(#char '\n')) {
      let line = rawLine.trim(#predicate(func c = c == ' ' or c == '\r' or c == '\t'));
      if (line == "") continue lines;
      if (line.startsWith(#text "#EXTM3U")) continue lines;
      if (line.startsWith(#text "#EXTINF")) {
        let comma = line.split(#char ',').toArray();
        let meta = if (comma.size() > 1) comma[0] else line;
        let name = if (comma.size() > 1) comma[1].trim(#predicate(func c = c == ' ')) else "";
        pendingName := ?name;
        pendingTvgId := attr(meta, "tvg-id") ?? "";
        pendingLogo := attr(meta, "tvg-logo") ?? "";
        pendingGroup := attr(meta, "group-title") ?? "";
        pendingUa := null;
        pendingRef := null;
        continue lines;
      };
      if (line.startsWith(#text "#EXTVLCOPT")) {
        switch (optValue(line, "#EXTVLCOPT:http-user-agent=")) {
          case (?v) pendingUa := ?v;
          case null {};
        };
        switch (optValue(line, "#EXTVLCOPT:http-referrer=")) {
          case (?v) pendingRef := ?v;
          case null {};
        };
        continue lines;
      };
      if (line.startsWith(#text "#")) continue lines;

      // A URL line: emit the pending channel if it is a usable stream URL.
      if (isHttpUrl(line)) {
        if (channels.size() >= Common.maxChannels) {
          return #err(#tooLarge("La lista supera el máximo de " # Common.maxChannels.toText() # " canales"));
        };
        let groupName = if (pendingGroup == "") uncategorizedName else pendingGroup;
        let catId = categoryIdFor(groupName);
        let name = pendingName ?? line;
        channels.add({
          id = channels.size();
          listId = 0;
          name;
          tvgId = pendingTvgId;
          logo = pendingLogo;
          categoryId = catId;
          categoryName = groupName;
          url = line;
          headers = {
            userAgent = pendingUa ?? defaultUa;
            referrer = pendingRef ?? defaultRef;
          };
        });
      };
      pendingName := null;
      pendingTvgId := "";
      pendingLogo := "";
      pendingGroup := "";
      pendingUa := null;
      pendingRef := null;
    };

    if (channels.size() == 0) return #err(#emptyPlaylist);

    // Compute channel counts per category.
    let channelArray = channels.toArray();
    let categories = List.empty<Category>();
    for (i in categoryIds.values()) {
      let name = categoryNames.at(i);
      let count = channelArray.filter(func c = c.categoryId == i).size();
      categories.add({ id = i; listId = 0; name; channelCount = count });
    };

    #ok({ channels = channelArray; categories = categories.toArray() });
  };

  // ── Multi-list helpers ─────────────────────────────────────────────────────

  // Namespaced channel id: unique across lists. `listId * 1_000_000 + local`.
  public func channelIdFor(listId : ListId, local : Nat) : Nat {
    listId * 1_000_000 + local;
  };

  // Namespaced category id: unique across lists.
  public func categoryIdFor(listId : ListId, local : Nat) : Nat {
    listId * 1_000_000 + local;
  };

  // Validate browser-parsed M3U content. Rejects empty arrays and entries with
  // an empty name or empty url.
  public func validateParsedChannels(channels : [ParsedChannel]) : ?AdminError {
    if (channels.size() == 0) {
      return ?#invalidM3uContent("La lista no contiene canales");
    };
    for (c in channels.values()) {
      if (c.name.trim(#predicate(func ch = ch == ' ')) == "") {
        return ?#invalidM3uContent("Hay un canal sin nombre");
      };
      if (c.url.trim(#predicate(func ch = ch == ' ')) == "") {
        return ?#invalidM3uContent("Hay un canal sin URL");
      };
    };
    null;
  };

  // Convert parsed channels into namespaced Channel records plus categories,
  // applying default UA/referrer fallback.
  public func buildFromParsed(
    listId : ListId,
    parsed : [ParsedChannel],
    defaultUa : ?Text,
    defaultRef : ?Text,
  ) : ParsedPlaylist {
    let ua = defaultUa ?? Common.defaultUserAgent;
    let ref = defaultRef ?? Common.defaultReferrer;

    let channels = List.empty<Channel>();
    let categoryNames = List.empty<Text>();
    let categoryLocals = List.empty<Nat>();

    func localCategoryFor(name : Text) : Nat {
      switch (categoryNames.findIndex(func n = n == name)) {
        case (?i) categoryLocals.at(i);
        case null {
          let id = categoryLocals.size();
          categoryNames.add(name);
          categoryLocals.add(id);
          id;
        };
      };
    };

    var local = 0;
    for (p in parsed.values()) {
      let groupName = if (p.groupTitle == "") uncategorizedName else p.groupTitle;
      let catLocal = localCategoryFor(groupName);
      channels.add({
        id = channelIdFor(listId, local);
        listId;
        name = p.name;
        tvgId = p.tvgId;
        logo = p.logo;
        categoryId = categoryIdFor(listId, catLocal);
        categoryName = groupName;
        url = p.url;
        headers = {
          userAgent = p.userAgent ?? ua;
          referrer = p.referrer ?? ref;
        };
      });
      local += 1;
    };

    let channelArray = channels.toArray();
    let categories = List.empty<Category>();
    for (i in categoryLocals.values()) {
      let name = categoryNames.at(i);
      let cid = categoryIdFor(listId, i);
      let count = channelArray.filter(func c = c.categoryId == cid).size();
      categories.add({ id = cid; listId; name; channelCount = count });
    };

    { channels = channelArray; categories = categories.toArray() };
  };

  // Recompute channelCount/categoryCount for one list from merged state.
  public func recomputeList(list : PlaylistList, channels : [Channel], categories : [Category]) : PlaylistList {
    let cc = channels.filter(func c = c.listId == list.id).size();
    let kc = categories.filter(func c = c.listId == list.id).size();
    { list with channelCount = cc; categoryCount = kc };
  };

  // Public projection of a list (credential-free).
  public func toListInfo(list : PlaylistList) : ListInfo {
    {
      id = list.id;
      name = list.name;
      kind = list.kind;
      channelCount = list.channelCount;
      categoryCount = list.categoryCount;
      lastUpdated = list.lastUpdated;
      serverUrl = list.serverUrl;
      status = list.status;
      lastError = list.lastError;
    };
  };

  // Build the public catalog summary from current state.
  public func buildSummary(state : CatalogState) : CatalogSummary {
    let lists = state.lists;
    let first = if (lists.size() > 0) lists[0].name else "";
    var hasUrl = false;
    var last : ?Timestamp = null;
    for (l in lists.values()) {
      switch (l.kind) {
        case (#m3uUrl) hasUrl := true;
        case _ {};
      };
      switch (l.lastUpdated) {
        case (?t) {
          switch (last) {
            case (?cur) if (t > cur) last := ?t;
            case _ last := ?t;
          };
        };
        case null {};
      };
    };
    {
      playlistName = first;
      hasPlaylistUrl = hasUrl;
      channelCount = state.channels.size();
      categoryCount = state.categories.size();
      listCount = lists.size();
      hasGuide = switch (state.guideUrl) { case (?g) g != ""; case null false };
      lastUpdated = last;
    };
  };

  // ── Guide download ─────────────────────────────────────────────────────────
  // Download and parse the XMLTV guide at `guideUrl`, persisting programmes into
  // `epgState`. Returns #noGuide when the download fails or nothing parses.
  public func downloadGuide(
    guideUrl : Text,
    epgState : EpgState,
    transform : OutCall.Transform,
  ) : async EpgStatus {
    let response = try {
      await OutCall.httpRequest({
        url = guideUrl;
        method = #get;
        headers = [];
        body = null;
        maxResponseBytes = Common.maxGuideBytes;
        transform;
      });
    } catch (_) {
      return #noGuide;
    };
    if (response.status < 200 or response.status >= 300) {
      return #noGuide;
    };
    if (response.body.size() > Common.maxGuideBytes.toNat()) {
      return #noGuide;
    };
    let body = switch (response.body.decodeUtf8()) {
      case (?t) t;
      case null return #noGuide;
    };
    let programmes = EpgLib.parseGuide(body);
    if (programmes.size() == 0) {
      return #noGuide;
    };
    let now = Time.now();
    epgState.programmes := programmes;
    epgState.lastUpdated := ?now;
    #guideAvailable({ lastUpdated = now; programmeCount = programmes.size() });
  };
};
