import OQL "mo:caffeineai-oql";

module {
  // Variant → tag text so `ListInfo` stays on the auto-derive path.
  public func _toRow(self : { #ready; #error }) : OQL.Value =
    #text(
      switch (self) {
        case (#ready) "ready";
        case (#error) "error";
      }
    );
};
