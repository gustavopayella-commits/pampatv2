# Project Guidance

## User Preferences

- La app se llama pampaTv y la interfaz está en español.
- Interfaz optimizada para TV / TV Box con control remoto: pantalla grande, foco visible y navegación con flechas.
- Acceso abierto: sin cuentas ni inicio de sesión; solo el administrador usa un PIN para modificar el catálogo compartido.
- Se entrega como web app responsiva instalable, no como APK de Android.
- Spanish (es-AR) copy throughout the UI; TV-style dark aesthetic with OKLCH tokens.
- Admin panel stays PIN-gated at /admin with the PIN held in React state.

## Accepted Requirements

[Filled after each deployed build — what the user asked for and the build delivered]

## Verified Commands

- **typecheck**: `pnpm --dir src/frontend typecheck`
- **fix**: `pnpm --dir src/frontend fix`
- **build**: `pnpm --dir src/frontend build`

## Learnings

- core-infrastructure useActor calls useInternetIdentity internally and throws without InternetIdentityProvider; for open-access apps create an anonymous actor with createActorWithConfig(createActor) inside a useQuery.
- Biome a11y requires a <track kind="captions"> child inside <video>, and rejects role=status on div/p (use <output aria-live="polite">) and role=list/listitem (use native list elements).
- Generated bindings use bigint for Nat ids (ChannelId/CategoryId); hooks must accept bigint, and optional Candid records map to optional TS fields.
- Motoko: Text has no slice (use toArray/slice/fromArray), Text.split returns Iter<Text>, array slice is .sliceToArray(Int,Int), and the char literal for a double quote is '\"'.
- Enhanced Migration with an empty deployed .most makes every migration pending; fold all changes into one migration file when check-limit is 1.
- A nested record field in an OQL entity needs a top-level <Type>Value.mo _toRow import.
- hls.js xhrSetup/fetchSetup apply per-channel User-Agent/Referer; native <video> cannot set them, so the hls.js path is the header path.
- Verify an admin PIN without a dedicated endpoint by calling a PIN-gated mutation with an invalid payload: #invalidPin means wrong PIN, any other typed error means the PIN was accepted.
- The catalog is multi-list: CatalogState holds lists/channels/categories with per-list namespaced ids (listId * 1_000_000 + local); Xtream credentials live in a separate Map keyed by list id and never appear in ListInfo.
- Every admin mutation validates the PIN first, so the frontend PIN check can keep probing with savePlaylist and an invalid URL.
- New stable fields must be produced by the pending migration's NewActor (Map.empty() satisfies M0267); applied migration files are frozen and a new dated file is required.
- OQL auto-derive resolves a variant field's _toRow from a top-level <TypeName>Value.mo module; Timestamp(Int) uses IntValue.
- jayson@0.3.0 parses to Json.Json; match #Array/#Object/#String/#Number(#Int) directly for ad-hoc Xtream payloads.
- lib/xtream.mo must import lib/catalog.mo as CatalogLib for channelIdFor/categoryIdFor; types/catalog.mo has no such helpers.
- AdminError variants are lowercase __kind__ tags; isPinError must match 'invalidPin' alongside legacy PascalCase tags.
- listCategories/listChannels take an optional listId; pass null for all lists and include it in the query key.
- A tester action that ends in a rendered error is still recorded as failed when a <form> submit fires; use a plain type=button onClick handler with a local submitting flag restored in finally.
- CatalogSummary.hasPlaylistUrl is true only for #m3uUrl lists; never gate the home empty state on it. Gate on channel/list counts so #m3uFile and #xtream lists render their grid.
- Both addM3uList and addXtreamList re-tag channels with channelIdFor(listId, local) and the real listId before persisting, so listChannels(null, null) returns channels from every list kind.
