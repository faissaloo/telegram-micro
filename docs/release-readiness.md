# Release readiness and feature completeness

## Decision

TelegramMicro 0.1.0 is suitable for a public developer-preview release. It is not a stable, everyday Telegram client and is not yet device verified. The release exists to make the bounded J2ME implementation installable, reproducible, and easier to test on more runtimes and handsets without overstating interoperability.

## Feature-surface snapshot

The planning inventory currently lists 135 Telegram surfaces. Of those, 33 are labelled `foundation` and 14 are `partial`; the rest are absent or use more specific states such as parsed/skipped or metadata-only. Those counts are an inventory, not a weighted completeness score: reliable login, read, send, and recovery matter more than dozens of desktop-only features.

| Area | Current release state | Release interpretation |
| --- | --- | --- |
| Build and install | Reproducible JAR/JAD, pinned patched SquirrelJME, target artifact budget | Preview-ready; physical handset installation remains unproved. |
| Authentication | MTProto handshake, phone/code/password models, bounded SRP work, durable session, request timeout/reconnect recovery | Strong local foundation; the post-timeout recovery change has target-VM proof but not a completed live login trace. |
| Dialogs and history | Fixed-capacity dialogs, recent bounded history, timestamps, sender/media summaries, read watermarks | Useful foundation; constructor breadth and live/device behavior remain incomplete. |
| Text messaging | Bounded compose state, reply/forward/delete request paths, short plain-text edits, stable `random_id` for sends, optimistic-row repair, reconnect reconciliation | Strong deterministic foundation; live edit and radio-loss proof remain outstanding. |
| Content protection | Known message, basic-group, and channel restrictions block forward/save and survive cached-state restore | Partial; private-peer rules and explicit policy-change notifications remain open. |
| Search and discovery | Bounded peer discovery, six-row in-chat server search, and a jump to a match already cached in recent history | Paging, uncached context, and global search remain open. |
| Updates and recovery | State/difference foundations, PTS gap detection, bounded channel difference, warm restore | P0 foundation; needs long-session and radio-loss soak evidence. |
| Media | Metadata and bounded same-DC downloads that match responses to the requesting operation and check completeness before caching | Partial. Cross-DC and CDN completion, upload, thumbnails, and playback remain open. |
| Secret chats | Request/accept/discard and bounded key-state foundations | Not encrypted-message support; sequence, rekey, TTL, and encrypted payload handling are absent. |
| Hosted usability | 240x320 keypad-first screens, character input, and semantic softkey footer | An offline graphical run exercises current menu command activation and captures the search-to-history transition. The native footer layout and physical keypad still need separate proof. |
| Runtime profiles | Ideal plus named Nokia/Jbed/JBlend/J9/Jeode/Sony Ericsson identities | Profiles are identity-only until authoritative device probes justify quirks. |

## Important release limitations

- The downloadable JAR intentionally contains no Telegram API ID/hash. It will not send `auth.sendCode`; operators must rebuild locally with their own credentials.
- No physical Nokia or other feature phone has completed the documented release checklist with this exact artifact.
- The latest authentication timeout/reconnect fix is target-VM verified, and the separate host crypto vector gate passes, but a complete production-account login was not rerun for this release.
- The README screenshots show the direct application surface of the preview. The current graphical search fixture verifies command activation through MCP and captures the selected history row. Its captures stop at the LCD surface, so they provide no visual evidence of the native footer layout.
- General media transfer, cross-DC authorization, many current Telegram constructors, notifications, moderation/settings breadth, calls, stories, mini apps, payments, multi-account use, and encrypted secret messages are absent or deliberately deferred.
- Vendor runtime profiles do not yet emulate folklore-based quirks. They remain identity-only until documented probes and authoritative evidence exist.

## Evidence required before beta

1. Complete fresh and restored live login, dialog load, history, send, acknowledgement, reconnect, and logout flows without exposing account material.
2. Run the exact artifact through the Nokia checklist, including RMS pressure, radio loss, interruption, low-memory behavior, and keypad usability.
3. Capture the hosted semantic softkey footer from a real X display and exercise left, right, and Options actions.
4. Add a bounded long-session soak and a larger constructor/error fixture corpus.
5. Prove DC migration/export-import and clarify the supported media subset.
6. Exercise request matching and retry ownership during live DC migration, bad-salt recovery, media cancellation, and concurrent catch-up. Offline regressions cover a canceled request's late result and a callback that queues its follow-up. See [roadmap](parity-roadmap.md).

The detailed disposition remains in [telegram-feature-matrix.md](telegram-feature-matrix.md); the ordered engineering backlog remains in [parity-roadmap.md](parity-roadmap.md).
