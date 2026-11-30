import Common "../types/common";
import Catalog "../types/catalog";
import CatalogLib "../lib/catalog";
import OutCall "mo:caffeineai-http-outcalls/outcall";
import Jayson "mo:jayson";
import Json "mo:jayson/Json";
import List "mo:core/List";
import Nat "mo:core/Nat";
import Text "mo:core/Text";

module {
  public type Channel = Catalog.Channel;
  public type Category = Catalog.Category;
  public type ListId = Catalog.ListId;
  public type AdminError = Catalog.AdminError;

  // Parsed Xtream payload: namespaced channels + categories for one list.
  public type XtreamData = {
    channels : [Channel];
    categories : [Category];
  };

  public type FetchResult = {
    #ok : XtreamData;
    #err : AdminError;
  };

  let uncategorizedName = "Sin categoría";

  // ── URL helpers ────────────────────────────────────────────────────────────

  func trimSlash(url : Text) : Text {
    var u = url.trim(#predicate(func c = c == ' '));
    while (u.endsWith(#text "/")) {
      u := u.trimEnd(#text "/");
    };
    u;
  };

  public func isHttpUrl(url : Text) : Bool {
    url.startsWith(#text "http://") or url.startsWith(#text "https://");
  };

  // Build a player_api.php URL for the given action.
  public func apiUrl(serverUrl : Text, username : Text, password : Text, action : Text) : Text {
    let base = trimSlash(serverUrl);
    base # "/player_api.php?username=" # username # "&password=" # password # "&action=" # action;
  };

  // ── JSON helpers ───────────────────────────────────────────────────────────

  func jsonText(j : Json.Json) : ?Text {
    switch (j) {
      case (#String s) ?s;
      case (#Number(#Int i)) ?i.toText();
      case _ null;
    };
  };

  // Read a field from a JSON object.
  func field(obj : [(Text, Json.Json)], name : Text) : ?Json.Json {
    switch (obj.find(func(kv) = kv.0 == name)) {
      case (?kv) ?kv.1;
      case null null;
    };
  };

  func fieldText(obj : [(Text, Json.Json)], name : Text) : Text {
    switch (field(obj, name)) {
      case (?v) jsonText(v) ?? "";
      case null "";
    };
  };

  // ── Fetch ──────────────────────────────────────────────────────────────────

  func fetchJson(url : Text, transform : OutCall.Transform) : async { #ok : Json.Json; #err : AdminError } {
    let response = try {
      await OutCall.httpRequest({
        url;
        method = #get;
        headers = [];
        body = null;
        maxResponseBytes = Common.maxXtreamResponseBytes;
        transform;
      });
    } catch (_) {
      return #err(#xtreamUnreachable("No se pudo conectar con el servidor Xtream"));
    };
    if (response.status < 200 or response.status >= 300) {
      return #err(#xtreamUnreachable("El servidor Xtream respondió con estado " # response.status.toText()));
    };
    if (response.body.size() > Common.maxXtreamResponseBytes.toNat()) {
      return #err(#xtreamUnreachable("La respuesta del servidor Xtream es demasiado grande"));
    };
    let body = switch (response.body.decodeUtf8()) {
      case (?t) t;
      case null return #err(#xtreamUnreachable("La respuesta del servidor Xtream no es texto válido"));
    };
    switch (Json.parse(body)) {
      case (?j) #ok(j);
      case null #err(#xtreamUnreachable("La respuesta del servidor Xtream no es JSON válido"));
    };
  };

  // Fetch categories and live streams from an Xtream server and map them to
  // namespaced channels/categories for `listId`. Never logs or returns credentials.
  public func fetchChannels(
    listId : ListId,
    serverUrl : Text,
    username : Text,
    password : Text,
    defaultUa : ?Text,
    defaultRef : ?Text,
    transform : OutCall.Transform,
  ) : async FetchResult {
    let ua = defaultUa ?? Common.defaultUserAgent;
    let ref = defaultRef ?? Common.defaultReferrer;

    // Categories.
    let catJson = switch (await fetchJson(apiUrl(serverUrl, username, password, "get_live_categories"), transform)) {
      case (#ok j) j;
      case (#err e) return #err(e);
    };
    let catArr = switch (catJson) {
      case (#Array a) a;
      case _ return #err(#xtreamAuthFailed("Credenciales Xtream inválidas o servidor no compatible"));
    };

    // Local category id -> name, plus namespaced Category records.
    let catNames = List.empty<Text>();
    let catLocals = List.empty<Nat>();
    let categories = List.empty<Category>();
    for (c in catArr.values()) {
      switch (c) {
        case (#Object obj) {
          let localId = fieldText(obj, "category_id");
          let name = fieldText(obj, "category_name");
          let local = catLocals.size();
          catLocals.add(local);
          catNames.add(name);
          categories.add({
            id = CatalogLib.categoryIdFor(listId, local);
            listId;
            name = if (name == "") uncategorizedName else name;
            channelCount = 0;
          });
          ignore localId;
        };
        case _ {};
      };
    };

    // Streams.
    let streamJson = switch (await fetchJson(apiUrl(serverUrl, username, password, "get_live_streams"), transform)) {
      case (#ok j) j;
      case (#err e) return #err(e);
    };
    let streamArr = switch (streamJson) {
      case (#Array a) a;
      case _ return #err(#xtreamAuthFailed("Credenciales Xtream inválidas o servidor no compatible"));
    };

    let base = trimSlash(serverUrl);
    let channels = List.empty<Channel>();
    var local = 0;
    for (s in streamArr.values()) {
      if (channels.size() >= Common.maxXtreamChannels) {
        return #err(#tooLarge("El servidor Xtream supera el máximo de " # Common.maxXtreamChannels.toText() # " canales"));
      };
      switch (s) {
        case (#Object obj) {
          let streamId = fieldText(obj, "stream_id");
          if (streamId == "") continue;
          let name = fieldText(obj, "name");
          let logo = fieldText(obj, "stream_icon");
          let catIdText = fieldText(obj, "category_id");
          let ext = switch (fieldText(obj, "container_extension")) {
            case "" "m3u8";
            case e e;
          };
          // Resolve category name from the fetched categories.
          var catName = uncategorizedName;
          var catLocal = 0;
          // Find matching category by its original id text.
          label findCat for (i in catLocals.values()) {
            let origId = switch (catArr[i]) {
              case (#Object o) fieldText(o, "category_id");
              case _ "";
            };
            if (origId == catIdText) {
              catName := catNames.at(i);
              catLocal := i;
              break findCat;
            };
          };
          if (catName == "") catName := uncategorizedName;
          let url = base # "/live/" # username # "/" # password # "/" # streamId # "." # ext;
          channels.add({
            id = CatalogLib.channelIdFor(listId, local);
            listId;
            name = if (name == "") streamId else name;
            tvgId = "";
            logo;
            categoryId = CatalogLib.categoryIdFor(listId, catLocal);
            categoryName = catName;
            url;
            headers = { userAgent = ua; referrer = ref };
          });
          local += 1;
        };
        case _ {};
      };
    };

    if (channels.size() == 0) {
      return #err(#emptyPlaylist);
    };

    // Recompute category channel counts.
    let channelArray = channels.toArray();
    let catArray = categories.toArray();
    let finalCats = catArray.map(func(c) {
      let count = channelArray.filter(func(ch) = ch.categoryId == c.id).size();
      { c with channelCount = count };
    });

    #ok({ channels = channelArray; categories = finalCats });
  };
};
