import AccessControl "mo:caffeineai-authorization/access-control";

module {
  type ChannelHeaders = {
    userAgent : Text;
    referrer : Text;
  };

  type Channel = {
    id : Nat;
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
    name : Text;
    channelCount : Nat;
  };

  type EpgProgramme = {
    channelTvgId : Text;
    title : Text;
    description : Text;
    start : Int;
    stop : Int;
  };

  type CatalogState = {
    var adminPinHash : Text;
    var playlistName : Text;
    var playlistUrl : Text;
    var guideUrl : ?Text;
    var defaultUserAgent : ?Text;
    var defaultReferrer : ?Text;
    var lastUpdated : ?Int;
    var channels : [Channel];
    var categories : [Category];
  };

  type EpgState = {
    var programmes : [EpgProgramme];
    var lastUpdated : ?Int;
  };

  type OldActor = {};

  type NewActor = {
    accessControlState : AccessControl.AccessControlState;
    catalogState : CatalogState;
    epgState : EpgState;
  };

  // FNV-1a 32-bit over UTF-8 bytes, rendered as decimal. Mirrors CatalogLib.hashPin.
  func hashText(text : Text) : Text {
    var h : Nat32 = 2_166_136_261;
    for (b in text.encodeUtf8().toArray().values()) {
      h := h ^ b.toNat32();
      h := h *% 16_777_619;
    };
    h.toText();
  };

  public func migration(_old : OldActor) : NewActor {
    {
      accessControlState = AccessControl.initState();
      catalogState = {
        var adminPinHash = hashText("1234");
        var playlistName = "";
        var playlistUrl = "";
        var guideUrl = null;
        var defaultUserAgent = null;
        var defaultReferrer = null;
        var lastUpdated = null;
        var channels = [];
        var categories = [];
      };
      epgState = {
        var programmes = [];
        var lastUpdated = null;
      };
    };
  };
};
