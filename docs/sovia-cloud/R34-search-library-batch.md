# R34 — Sections 02 and 03

Search: replaced top-result ranking with a pure tested policy, consolidated genre header collapse, rewrote suggestion-row rendering and input debounce. Large existing screens still contain inherited UI orchestration. GenreDescriptions and SuggestionModels remain unchanged. Search is not fully replaced.

Library: replaced OnlinePlaylistViewModel, PlaylistsViewModel, TopPlaylistViewModel, LibraryImportedViewModel, IndexGlide, LibraryCachedTab, LibraryArtistsScreen and LibraryPlaylistsScreen. Online playlist fetching now has one owner for initial and continuation requests, cancellation and generation checks, and cyclic cursor protection. Original route and state contracts retained. Top route parsing now safely defaults malformed limits to 50. The original database and provider contracts, existing resources, data storage and signing are unchanged. Remaining large library screens and partially rewritten files still need substantive replacement.

The R33 failure was an HTTP 429 Maven dependency download, before app compilation. This commit has not been compiled. Three ranking regression tests were added. No clean-room or licensing clearance claim; no manual release or OTA. Third-party libraries and license notices retained.
