import Common "common";

module {
  public type Timestamp = Common.Timestamp;
  public type ChannelId = Common.ChannelId;
  public type CategoryId = Common.CategoryId;
  public type ListId = Common.ListId;

  // Per-channel playback headers. `userAgent` / `referrer` are the effective values
  // (channel #EXTVLCOPT override, else list default, else app default).
  public type ChannelHeaders = {
    userAgent : Text;
    referrer : Text;
  };

  // A single channel parsed from an M3U playlist or fetched from an Xtream server.
  // `id` is namespaced per list so a second source cannot collide with the first.
  // `listId` is the owning list. Existing fields are preserved for OQL
  // (`ChannelHeadersValue.mo` `_toRow` relies on the nested `headers` record).
  public type Channel = {
    id : ChannelId;
    listId : ListId;
    name : Text;
    tvgId : Text;
    logo : Text;
    categoryId : CategoryId;
    categoryName : Text;
    url : Text;
    headers : ChannelHeaders;
  };

  // A category (group-title) with the number of channels it contains.
  // `id` is namespaced per list; `listId` is the owning list.
  public type Category = {
    id : CategoryId;
    listId : ListId;
    name : Text;
    channelCount : Nat;
  };

  // ---------------------------------------------------------------------------
  // Playlist lists (multiple sources)
  // ---------------------------------------------------------------------------

  // The kind of source a list was created from.
  public type ListKind = {
    #m3uFile; // uploaded .m3u/.m3u8 file, parsed in the browser
    #m3uUrl; // remote M3U URL (existing savePlaylist flow)
    #xtream; // Xtream Codes server
  };

  // Lifecycle status of a list. Xtream lists may be #error after a failed refresh.
  public type ListStatus = {
    #ready;
    #error;
  };

  // One playlist list as stored in the backend. NEVER contains Xtream credentials.
  // `serverUrl` is only meaningful for `#xtream` lists (empty otherwise).
  // `lastError` carries the last refresh failure message for `#error` lists.
  public type PlaylistList = {
    id : ListId;
    name : Text;
    kind : ListKind;
    channelCount : Nat;
    categoryCount : Nat;
    lastUpdated : ?Timestamp;
    serverUrl : Text;
    status : ListStatus;
    lastError : ?Text;
  };

  // Public projection of a list for the admin list manager and the public catalog.
  // Structurally identical to `PlaylistList` and guaranteed credential-free.
  public type ListInfo = {
    id : ListId;
    name : Text;
    kind : ListKind;
    channelCount : Nat;
    categoryCount : Nat;
    lastUpdated : ?Timestamp;
    serverUrl : Text;
    status : ListStatus;
    lastError : ?Text;
  };

  // Admin-only Xtream credentials. Used internally by the backend to call the
  // Xtream API. NEVER returned by any public query and never part of `ListInfo`.
  public type XtreamCredentials = {
    serverUrl : Text;
    username : Text;
    password : Text;
  };

  // ---------------------------------------------------------------------------
  // Public catalog projections
  // ---------------------------------------------------------------------------

  // Public catalog summary across all lists. Never contains the admin PIN.
  public type CatalogSummary = {
    playlistName : Text;
    hasPlaylistUrl : Bool;
    channelCount : Nat;
    categoryCount : Nat;
    listCount : Nat;
    hasGuide : Bool;
    lastUpdated : ?Timestamp;
  };

  // Admin-supplied playlist configuration (existing single-URL flow, kept as one list kind).
  public type PlaylistConfig = {
    playlistUrl : Text;
    playlistName : Text;
    guideUrl : ?Text;
    defaultUserAgent : ?Text;
    defaultReferrer : ?Text;
  };

  // ---------------------------------------------------------------------------
  // New admin request payloads
  // ---------------------------------------------------------------------------

  // A channel already parsed in the browser from an uploaded .m3u/.m3u8 file.
  // `groupTitle` becomes the category name; `userAgent`/`referrer` are optional
  // per-channel #EXTVLCOPT overrides.
  public type ParsedChannel = {
    name : Text;
    tvgId : Text;
    logo : Text;
    groupTitle : Text;
    url : Text;
    userAgent : ?Text;
    referrer : ?Text;
  };

  // ---------------------------------------------------------------------------
  // Admin result / error variants
  // ---------------------------------------------------------------------------

  public type AdminError = {
    #invalidPin;
    #invalidUrl : Text;
    #downloadFailed : Text;
    #parseFailed : Text;
    #tooLarge : Text;
    #emptyPlaylist;
    // New multi-list errors.
    #invalidM3uContent : Text; // uploaded file was not a valid M3U list
    #invalidXtreamUrl : Text; // Xtream server URL is malformed / not http(s)
    #xtreamAuthFailed : Text; // Xtream rejected the username/password
    #xtreamUnreachable : Text; // Xtream server could not be reached
    #listNotFound : ListId; // no list with this id
    #tooManyLists : Nat; // maxLists reached
  };

  public type AdminResult = {
    #ok : CatalogSummary;
    #err : AdminError;
  };

  // Result of a list mutation: returns the affected list projection on success.
  public type ListResult = {
    #ok : ListInfo;
    #err : AdminError;
  };

  public type PinResult = {
    #ok;
    #err : AdminError;
  };

  // ---------------------------------------------------------------------------
  // Persisted catalog state
  // ---------------------------------------------------------------------------

  // Persisted catalog state. Shared by the actor (stable field) and the
  // catalog/epg mixins (passed by reference).
  //
  // Multi-list model: `lists` holds every source; `channels` and `categories`
  // hold the merged, per-list-namespaced entries (each carries `listId`).
  // `nextListId` allocates stable list ids.
  //
  // MIGRATION NOTE (implementation task owns the migration file): the previous
  // single-playlist state had `playlistName`, `playlistUrl`, `guideUrl`,
  // `defaultUserAgent`, `defaultReferrer`, `lastUpdated`, `channels`, `categories`.
  // The migration must:
  //   1. Keep `adminPinHash`, `guideUrl`, `defaultUserAgent`, `defaultReferrer`.
  //   2. If the old `playlistUrl` is non-empty, create one `#m3uUrl` list
  //      (id = 0) named from old `playlistName`, and re-tag every old channel and
  //      category with `listId = 0` (their ids are already unique within that list).
  //   3. Otherwise start with `lists = []` and empty channels/categories.
  //   4. Set `nextListId` to the next free id (1 when a list was created, else 0).
  //   5. `playlistName`/`playlistUrl`/`lastUpdated` are dropped from state; the
  //      summary derives them from `lists`.
  public type CatalogState = {
    var adminPinHash : Text;
    var guideUrl : ?Text;
    var defaultUserAgent : ?Text;
    var defaultReferrer : ?Text;
    var lists : [PlaylistList];
    var channels : [Channel];
    var categories : [Category];
    var nextListId : Nat;
  };
};
