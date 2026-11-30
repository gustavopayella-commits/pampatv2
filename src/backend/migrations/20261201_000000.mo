import AccessControl "mo:caffeineai-authorization/access-control";
import Map "mo:core/Map";

module {
  // ── Old (single-playlist) shape — matches 20261130_000000.mo NewActor ──────
  type OldChannelHeaders = {
    userAgent : Text;
    referrer : Text;
  };

  type OldChannel = {
    id : Nat;
    name : Text;
    tvgId : Text;
    logo : Text;
    categoryId : Nat;
    categoryName : Text;
    url : Text;
    headers : OldChannelHeaders;
  };

  type OldCategory = {
    id : Nat;
    name : Text;
    channelCount : Nat;
  };

  type OldCatalogState = {
    var adminPinHash : Text;
    var playlistName : Text;
    var playlistUrl : Text;
    var guideUrl : ?Text;
    var defaultUserAgent : ?Text;
    var defaultReferrer : ?Text;
    var lastUpdated : ?Int;
    var channels : [OldChannel];
    var categories : [OldCategory];
  };

  type OldEpgProgramme = {
    channelTvgId : Text;
    title : Text;
    description : Text;
    start : Int;
    stop : Int;
  };

  type OldEpgState = {
    var programmes : [OldEpgProgramme];
    var lastUpdated : ?Int;
  };

  type OldActor = {
    accessControlState : AccessControl.AccessControlState;
    catalogState : OldCatalogState;
    epgState : OldEpgState;
  };

  // ── New (multi-list) shape ─────────────────────────────────────────────────
  type ChannelHeaders = {
    userAgent : Text;
    referrer : Text;
  };

  type Channel = {
    id : Nat;
    listId : Nat;
    name : Text;
    tvgId : Text;
    logo : Text;
    categoryId : Nat;
    categoryName : Text;
    url : Text;
    headers : ChannelHeaders;
  };

  type Category = {
    id : Nat;
    listId : Nat;
    name : Text;
    channelCount : Nat;
  };

  type ListKind = { #m3uFile; #m3uUrl; #xtream };
  type ListStatus = { #ready; #error };

  type PlaylistList = {
    id : Nat;
    name : Text;
    kind : ListKind;
    channelCount : Nat;
    categoryCount : Nat;
    lastUpdated : ?Int;
    serverUrl : Text;
    status : ListStatus;
    lastError : ?Text;
  };

  type CatalogState = {
    var adminPinHash : Text;
    var guideUrl : ?Text;
    var defaultUserAgent : ?Text;
    var defaultReferrer : ?Text;
    var lists : [PlaylistList];
    var channels : [Channel];
    var categories : [Category];
    var nextListId : Nat;
  };

  type EpgProgramme = {
    channelTvgId : Text;
    title : Text;
    description : Text;
    start : Int;
    stop : Int;
  };

  type EpgState = {
    var programmes : [EpgProgramme];
    var lastUpdated : ?Int;
  };

  // Admin-only Xtream credentials, keyed by list id. Never returned publicly.
  type XtreamCredentials = {
    serverUrl : Text;
    username : Text;
    password : Text;
  };

  type NewActor = {
    accessControlState : AccessControl.AccessControlState;
    catalogState : CatalogState;
    epgState : EpgState;
    xtreamCredentials : Map.Map<Nat, XtreamCredentials>;
  };

  public func migration(old : OldActor) : NewActor {
    let oldCat = old.catalogState;
    let hasUrl = oldCat.playlistUrl != "";

    // Fold the old single playlist into list id 0 when a URL existed.
    let lists : [PlaylistList] = if (hasUrl) {
      [{
        id = 0;
        name = oldCat.playlistName;
        kind = #m3uUrl;
        channelCount = oldCat.channels.size();
        categoryCount = oldCat.categories.size();
        lastUpdated = oldCat.lastUpdated;
        serverUrl = "";
        status = #ready;
        lastError = null;
      }];
    } else {
      [];
    };

    let channels : [Channel] = if (hasUrl) {
      oldCat.channels.map(func(c) {
        {
          id = c.id;
          listId = 0;
          name = c.name;
          tvgId = c.tvgId;
          logo = c.logo;
          categoryId = c.categoryId;
          categoryName = c.categoryName;
          url = c.url;
          headers = { userAgent = c.headers.userAgent; referrer = c.headers.referrer };
        };
      });
    } else {
      [];
    };

    let categories : [Category] = if (hasUrl) {
      oldCat.categories.map(func(c) {
        { id = c.id; listId = 0; name = c.name; channelCount = c.channelCount };
      });
    } else {
      [];
    };

    {
      accessControlState = old.accessControlState;
      catalogState = {
        var adminPinHash = oldCat.adminPinHash;
        var guideUrl = oldCat.guideUrl;
        var defaultUserAgent = oldCat.defaultUserAgent;
        var defaultReferrer = oldCat.defaultReferrer;
        var lists;
        var channels;
        var categories;
        var nextListId = if (hasUrl) 1 else 0;
      };
      epgState = {
        var programmes = old.epgState.programmes;
        var lastUpdated = old.epgState.lastUpdated;
      };
      xtreamCredentials = Map.empty();
    };
  };
};
