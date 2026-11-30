import Common "../types/common";
import Epg "../types/epg";
import List "mo:core/List";
import Nat "mo:core/Nat";
import Text "mo:core/Text";

module {
  public type EpgProgramme = Epg.EpgProgramme;
  public type ChannelEpg = Epg.ChannelEpg;
  public type EpgStatus = Epg.EpgStatus;

  // Extract the text content of the first `<tag ...>...</tag>` block in `xml`.
  func tagContent(xml : Text, tag : Text) : ?Text {
    let open = "<" # tag;
    let close = "</" # tag # ">";
    let parts = xml.split(#text open).toArray();
    if (parts.size() < 2) return null;
    let afterOpen = parts[1];
    // Drop the remainder of the opening tag (attributes / closing '>').
    let gt = afterOpen.split(#char '>').toArray();
    if (gt.size() < 2) return null;
    let inner = gt[1].split(#text close).toArray();
    if (inner.size() < 1) return null;
    ?inner[0];
  };

  // Parse an XMLTV timestamp "YYYYMMDDHHMMSS +ZZZZ" into nanoseconds since epoch.
  func parseXmltvTime(raw : Text) : ?Common.Timestamp {
    let trimmed = raw.trim(#predicate(func c = c == ' '));
    let parts = trimmed.split(#char ' ').toArray();
    if (parts.size() < 1) return null;
    let chars = parts[0].toArray();
    if (chars.size() < 14) return null;
    func seg(a : Nat, b : Nat) : ?Nat {
      Text.fromIter(chars.sliceToArray(a.toInt(), b.toInt()).values()).toNat();
    };
    let year = seg(0, 4);
    let month = seg(4, 6);
    let day = seg(6, 8);
    let hour = seg(8, 10);
    let minute = seg(10, 12);
    let second = seg(12, 14);
    switch (year, month, day, hour, minute, second) {
      case (?y, ?mo, ?d, ?h, ?mi, ?s) {
        let days = daysFromCivil(y, mo, d);
        let secs = days * 86_400 + h.toInt() * 3_600 + mi.toInt() * 60 + s.toInt();
        ?(secs * 1_000_000_000);
      };
      case _ null;
    };
  };

  // Days since 1970-01-01 for a proleptic Gregorian date (Howard Hinnant's algorithm).
  func daysFromCivil(y0 : Nat, m : Nat, d : Nat) : Int {
    let y : Int = if (m <= 2) y0.toInt() - 1 else y0.toInt();
    let era : Int = (if (y >= 0) y else y - 399) / 400;
    let yoe : Int = y - era * 400;
    let mp : Int = if (m > 2) m.toInt() - 3 else m.toInt() + 9;
    let doy : Int = (153 * mp + 2) / 5 + d.toInt() - 1;
    let doe : Int = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe - 719_468;
  };

  // Parse an XMLTV guide body into programmes keyed by channel tvg-id.
  public func parseGuide(body : Text) : [EpgProgramme] {
    let programmes = List.empty<EpgProgramme>();
    let blocks = body.split(#text "<programme").toArray();
    // blocks[0] is the preamble; each subsequent block is one programme.
    label scan for (i in Nat.range(1, blocks.size())) {
      let block = blocks[i];
      let gt = block.split(#char '>').toArray();
      if (gt.size() < 2) continue scan;
      let attrs = gt[0];
      let content = gt[1];
      let channel = attrValue(attrs, "channel") ?? "";
      if (channel == "") continue scan;
      let start = switch (parseXmltvTime(attrValue(attrs, "start") ?? "")) {
        case (?t) t;
        case null continue scan;
      };
      let stop = switch (parseXmltvTime(attrValue(attrs, "stop") ?? "")) {
        case (?t) t;
        case null continue scan;
      };
      let title = tagContent(content, "title") ?? "";
      let description = tagContent(content, "desc") ?? "";
      programmes.add({
        channelTvgId = channel;
        title;
        description;
        start;
        stop;
      });
    };
    programmes.toArray();
  };

  // Extract `key="value"` from an XML attribute string.
  func attrValue(attrs : Text, key : Text) : ?Text {
    let needle = key # "=\"";
    let parts = attrs.split(#text needle).toArray();
    if (parts.size() < 2) return null;
    let end = parts[1].split(#char '\"').toArray();
    if (end.size() < 2) return null;
    ?end[0];
  };

  // Select current and next programme for a channel at `now`.
  public func currentAndNext(programmes : [EpgProgramme], now : Common.Timestamp) : ChannelEpg {
    let channelTvgId = switch (programmes.size()) {
      case (0) "";
      case (_) programmes[0].channelTvgId;
    };
    var current : ?EpgProgramme = null;
    var next : ?EpgProgramme = null;
    for (p in programmes.values()) {
      if (p.start <= now and now < p.stop) {
        current := ?p;
      } else if (p.start > now) {
        switch (next) {
          case (?n) {
            if (p.start < n.start) next := ?p;
          };
          case null next := ?p;
        };
      };
    };
    { channelTvgId; current; next };
  };
};
