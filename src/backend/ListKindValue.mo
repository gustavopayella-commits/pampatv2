import OQL "mo:caffeineai-oql";

module {
  // Variant → tag text so `ListInfo` stays on the auto-derive path.
  public func _toRow(self : { #m3uFile; #m3uUrl; #xtream }) : OQL.Value =
    #text(
      switch (self) {
        case (#m3uFile) "m3uFile";
        case (#m3uUrl) "m3uUrl";
        case (#xtream) "xtream";
      }
    );
};
