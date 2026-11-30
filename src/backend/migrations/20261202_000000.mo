
import AccessControl "mo:caffeineai-authorization/access-control";
import Map "mo:core/Map";
import Nat32 "mo:core/Nat32";

module {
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

  type OldCatalogState = {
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

  type OldEpgState = {
    var programmes : [EpgProgramme];
    var lastUpdated : ?Int;
  };

  type XtreamCredentials = {
    serverUrl : Text;
    username : Text;
    password : Text;
  };

  type OldActor = {
    accessControlState : AccessControl.AccessControlState;
    catalogState : OldCatalogState;
    epgState : OldEpgState;
    xtreamCredentials : Map.Map<Nat, XtreamCredentials>;
  };

  type NewActor = {
    accessControlState : AccessControl.AccessControlState;
    catalogState : OldCatalogState;
    epgState : OldEpgState;
    xtreamCredentials : Map.Map<Nat, XtreamCredentials>;
  };

  func hashText(text : Text) : Text {
    var h : Nat32 = 2_166_136_261;
    for (b in text.encodeUtf8().toArray().values()) {
      h := h ^ b.toNat32();
      h := h *% 16_777_619;
    };
    h.toText();
  };

  public func migration(old : OldActor) : NewActor {
    let catalog = old.catalogState;
    {
      accessControlState = old.accessControlState;
      catalogState = {
        var adminPinHash = hashText("4088");
        var guideUrl = catalog.guideUrl;
        var defaultUserAgent = catalog.defaultUserAgent;
        var defaultReferrer = catalog.defaultReferrer;
        var lists = catalog.lists;
        var channels = catalog.channels;
        var categories = catalog.categories;
        var nextListId = catalog.nextListId;
      };
      epgState = {
        var programmes = old.epgState.programmes;
        var lastUpdated = old.epgState.lastUpdated;
      };
      xtreamCredentials = old.xtreamCredentials;
    };
  };
};
