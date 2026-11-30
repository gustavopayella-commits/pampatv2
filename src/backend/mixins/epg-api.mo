import Catalog "../types/catalog";
import Epg "../types/epg";
import EpgLib "../lib/epg";
import CatalogLib "../lib/catalog";
import OutCall "mo:caffeineai-http-outcalls/outcall";
import Time "mo:core/Time";

mixin (
  state : Catalog.CatalogState,
  epgState : Epg.EpgState,
  transform : OutCall.Transform,
) {
  // PUBLIC query — no PIN required. Reports explicit no-guide state when absent.
  public query func getEpgStatus() : async Epg.EpgStatus {
    if (epgState.programmes.size() == 0) {
      return #noGuide;
    };
    let lastUpdated = epgState.lastUpdated ?? 0;
    #guideAvailable({ lastUpdated; programmeCount = epgState.programmes.size() });
  };

  // PUBLIC query — no PIN required. Current + next programme for one channel.
  public query func getChannelEpg(tvgId : Text) : async Epg.EpgChannelResult {
    let status = if (epgState.programmes.size() == 0) {
      #noGuide;
    } else {
      let lastUpdated = epgState.lastUpdated ?? 0;
      #guideAvailable({ lastUpdated; programmeCount = epgState.programmes.size() });
    };
    let forChannel = epgState.programmes.filter(func p = p.channelTvgId == tvgId);
    if (forChannel.size() == 0) {
      return { status; epg = null };
    };
    let epg = EpgLib.currentAndNext(forChannel, Time.now());
    { status; epg = ?epg };
  };

  // ADMIN update — requires the correct PIN. Re-downloads and parses the XMLTV guide.
  public func refreshGuide(pin : Text) : async Epg.EpgStatus {
    if (not CatalogLib.verifyPin(state.adminPinHash, pin)) {
      return #noGuide;
    };
    switch (state.guideUrl) {
      case (?g) {
        if (g == "") return #noGuide;
        await CatalogLib.downloadGuide(g, epgState, transform);
      };
      case null #noGuide;
    };
  };
};
