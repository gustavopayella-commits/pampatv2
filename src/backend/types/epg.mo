import Common "common";

module {
  public type Timestamp = Common.Timestamp;

  // A single programme from the XMLTV guide.
  public type EpgProgramme = {
    channelTvgId : Text;
    title : Text;
    description : Text;
    start : Timestamp;
    stop : Timestamp;
  };

  // Current + next programme for one channel.
  public type ChannelEpg = {
    channelTvgId : Text;
    current : ?EpgProgramme;
    next : ?EpgProgramme;
  };

  // Explicit guide state so the UI can distinguish "no guide" from "empty".
  public type EpgStatus = {
    #noGuide;
    #guideAvailable : {
      lastUpdated : Timestamp;
      programmeCount : Nat;
    };
  };

  // EPG read payload for a channel.
  public type EpgChannelResult = {
    status : EpgStatus;
    epg : ?ChannelEpg;
  };

  // Persisted guide state. Programmes are derived data, never exposed via OQL.
  public type EpgState = {
    var programmes : [EpgProgramme];
    var lastUpdated : ?Timestamp;
  };
};
