# Индекс исходных тестов

Названия методов служат указателями для переноса проверок. Наличие теста не доказывает его успешность.

## [ApplicationTest:1](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L1)

- [ApplicationTest:27](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L27) reset
- [ApplicationTest:32](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L32) `bootstrap login and me`
- [ApplicationTest:58](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L58) `remember me sets persistent cookie max-age while default is session cookie`
- [ApplicationTest:93](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L93) `login cannot provision a privileged account`
- [ApplicationTest:108](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L108) `bootstrap status is public and turns off after the first administrator`
- [ApplicationTest:124](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L124) `login error returns 401`
- [ApplicationTest:139](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L139) `access without session is rejected`
- [ApplicationTest:146](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L146) `admin creates another user`
- [ApplicationTest:168](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L168) `direct access to another user is forbidden`
- [ApplicationTest:194](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L194) `login sets secure session cookie attributes`
- [ApplicationTest:218](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L218) `login sets lax non secure session cookie by default`
- [ApplicationTest:240](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L240) `logout clears cookie with same attributes`
- [ApplicationTest:272](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L272) `logout with malformed cookie returns 200 and clears cookie`
- [ApplicationTest:292](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L292) `bootstrap is atomic and second bootstrap fails`
- [ApplicationTest:321](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L321) `cors allows configured origins and rejects others`
- [ApplicationTest:337](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L337) `cors allows json post from configured origin`
- [ApplicationTest:356](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L356) `change password rejects wrong current password`
- [ApplicationTest:375](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L375) `change password invalidates old password and enables new password`
- [ApplicationTest:412](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L412) `login and me return actual permissions`
- [ApplicationTest:436](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L436) `blank login or fullName rejected`
- [ApplicationTest:464](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L464) `login throttling blocks after threshold`
- [ApplicationTest:491](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L491) `successful login clears failed attempts`
- [ApplicationTest:528](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L528) `deactivate user revokes session`
- [ApplicationTest:567](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L567) `role change revokes session`
- [ApplicationTest:605](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L605) `user options are available without users read_any and contain only id and fullName`
- [ApplicationTest:640](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L640) `user options exclude inactive users`
- [ApplicationTest:674](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L674) `admin resets user password and revokes active sessions`
- [ApplicationTest:729](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L729) `user options require authentication`
- [ApplicationTest:793](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L793) setup
- [ApplicationTest:799](../../server/src/test/kotlin/org/example/project/ApplicationTest.kt#L799) tearDown

## [ApprovalRoutesTest:1](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L1)

- [ApprovalRoutesTest:26](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L26) reset
- [ApprovalRoutesTest:32](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L32) `sequential route approves demand via adapter and blocks direct approve`
- [ApprovalRoutesTest:94](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L94) `reject requires comment and terminates route without approving demand`
- [ApprovalRoutesTest:125](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L125) `second active route rejected and start is idempotent by key user and content`
- [ApprovalRoutesTest:161](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L161) `stale target version rejects decision`
- [ApprovalRoutesTest:182](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L182) `removing last undecided approver cannot advance a stale route`
- [ApprovalRoutesTest:213](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L213) `parallel stage ALL requires every assignee and forbids double decision`
- [ApprovalRoutesTest:251](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L251) `parallel stage ANY completes on first decision`
- [ApprovalRoutesTest:280](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L280) `route cancellation by right unlocks demand cancellation`
- [ApprovalRoutesTest:323](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L323) `template requires explicit decision policy and supported target type`
- [ApprovalRoutesTest:342](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L342) `manual assignee management by right with auto advance on removal`
- [ApprovalRoutesTest:385](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L385) `route read requires access to target`
- [ApprovalRoutesTest:677](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L677) setup
- [ApprovalRoutesTest:683](../../server/src/test/kotlin/org/example/project/ApprovalRoutesTest.kt#L683) tearDown

## [AssistantRoutesTest:1](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L1)

- [AssistantRoutesTest:38](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L38) reset
- [AssistantRoutesTest:43](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L43) `assistant endpoints require authentication and validate empty messages`
- [AssistantRoutesTest:76](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L76) `assistant service filters tools by permissions and completes tool round`
- [AssistantRoutesTest:163](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L163) `assistant file extractor parses md txt pdf and jpg attachments`
- [AssistantRoutesTest:203](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L203) `confirmDraft creates supplier nomenclature and demand via real services`
- [AssistantRoutesTest:333](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L333) setup
- [AssistantRoutesTest:339](../../server/src/test/kotlin/org/example/project/AssistantRoutesTest.kt#L339) tearDown

## [AttachmentMessageRoutesTest:1](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L1)

- [AttachmentMessageRoutesTest:31](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L31) reset
- [AttachmentMessageRoutesTest:36](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L36) `task chat message with file is listed and downloadable by participants only`
- [AttachmentMessageRoutesTest:88](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L88) `idempotent retry of task chat file message creates no duplicates`
- [AttachmentMessageRoutesTest:131](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L131) `closed task rejects message with file`
- [AttachmentMessageRoutesTest:152](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L152) `conversation message with file is delivered with access checks`
- [AttachmentMessageRoutesTest:197](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L197) `task chat accepts three files and idempotent retry reuses all attachments`
- [AttachmentMessageRoutesTest:224](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L224) `conversation accepts two files and repeat does not duplicate stored files`
- [AttachmentMessageRoutesTest:252](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L252) `multipart rejects count per-file and aggregate limits without leftovers`
- [AttachmentMessageRoutesTest:279](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L279) `validation failure removes every prepared file`
- [AttachmentMessageRoutesTest:301](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L301) `task transaction rollback deletes both prepared files and all database rows`
- [AttachmentMessageRoutesTest:332](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L332) `conversation transaction rollback deletes both prepared files and all database rows`
- [AttachmentMessageRoutesTest:372](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L372) `concurrent multipart retries keep one message and discard losing prepared files`
- [AttachmentMessageRoutesTest:407](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L407) `message send returns stable 429 while history remains readable`
- [AttachmentMessageRoutesTest:680](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L680) setup
- [AttachmentMessageRoutesTest:686](../../server/src/test/kotlin/org/example/project/AttachmentMessageRoutesTest.kt#L686) tearDown

## [AttachmentRoutesTest:1](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L1)

- [AttachmentRoutesTest:29](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L29) reset
- [AttachmentRoutesTest:34](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L34) `anonymous cannot read task attachments`
- [AttachmentRoutesTest:40](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L40) `assignee can upload list and download task attachment`
- [AttachmentRoutesTest:93](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L93) `observer has read only access to task attachments`
- [AttachmentRoutesTest:139](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L139) `stranger cannot list download or delete attachment`
- [AttachmentRoutesTest:176](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L176) `unsupported extension is rejected`
- [AttachmentRoutesTest:201](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L201) `mismatched content type is rejected`
- [AttachmentRoutesTest:226](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L226) `empty file is rejected`
- [AttachmentRoutesTest:251](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L251) `file larger than 25 MB is rejected by actual size`
- [AttachmentRoutesTest:281](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L281) `closed task attachments are read only`
- [AttachmentRoutesTest:327](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L327) `project owner manages attachments, member has read only`
- [AttachmentRoutesTest:374](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L374) `delete removes attachment and writes audit`
- [AttachmentRoutesTest:639](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L639) setup
- [AttachmentRoutesTest:650](../../server/src/test/kotlin/org/example/project/AttachmentRoutesTest.kt#L650) tearDown

## [BomRoutesTest:1](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L1)

- [BomRoutesTest:27](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L27) reset
- [BomRoutesTest:33](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L33) `create model revision lines and approve`
- [BomRoutesTest:75](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L75) `copy revision requires reason and keeps lines`
- [BomRoutesTest:110](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L110) `approve and activate replaces previous active revision`
- [BomRoutesTest:137](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L137) `cycle in bom is rejected on approve`
- [BomRoutesTest:162](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L162) `loss pct 100 is rejected`
- [BomRoutesTest:190](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L190) `explode sums requirements and shows wms indicators`
- [BomRoutesTest:242](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L242) `permissions are enforced on server`
- [BomRoutesTest:567](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L567) setup
- [BomRoutesTest:573](../../server/src/test/kotlin/org/example/project/BomRoutesTest.kt#L573) tearDown

## [ChatExperienceSchemaTest:1](../../server/src/test/kotlin/org/example/project/ChatExperienceSchemaTest.kt#L1)

- [ChatExperienceSchemaTest:24](../../server/src/test/kotlin/org/example/project/ChatExperienceSchemaTest.kt#L24) init
- [ChatExperienceSchemaTest:30](../../server/src/test/kotlin/org/example/project/ChatExperienceSchemaTest.kt#L30) `conversation experience migration creates separate tables and constraints`
- [ChatExperienceSchemaTest:132](../../server/src/test/kotlin/org/example/project/ChatExperienceSchemaTest.kt#L132) `task chat revisions extend existing messages without another reply column`

## [ChatRoutesTest:1](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L1)

- [ChatRoutesTest:28](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L28) reset
- [ChatRoutesTest:33](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L33) `task participant can read history and send idempotent messages`
- [ChatRoutesTest:85](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L85) `closed task is read only`
- [ChatRoutesTest:114](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L114) `project member can read project task chat without task participant record`
- [ChatRoutesTest:145](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L145) `department employee can read department task chat`
- [ChatRoutesTest:175](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L175) `stranger cannot access task chat`
- [ChatRoutesTest:202](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L202) `system event has separate type and is visible in history`
- [ChatRoutesTest:233](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L233) `cursor pagination returns messages after last seen id`
- [ChatRoutesTest:271](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L271) `observer participant has read only access`
- [ChatRoutesTest:299](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L299) `coexecutor participant can send messages`
- [ChatRoutesTest:326](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L326) `project member without participant record has view only access`
- [ChatRoutesTest:363](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L363) `department employee has view only access`
- [ChatRoutesTest:399](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L399) `same idempotency key is allowed in different tasks`
- [ChatRoutesTest:443](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L443) `system event is forbidden in closed task`
- [ChatRoutesTest:466](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L466) `system event has author and timestamp`
- [ChatRoutesTest:698](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L698) setup
- [ChatRoutesTest:709](../../server/src/test/kotlin/org/example/project/ChatRoutesTest.kt#L709) tearDown

## [ChatWebSocketTest:1](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L1)

- [ChatWebSocketTest:41](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L41) reset
- [ChatWebSocketTest:46](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L46) `authorized participant receives new message over websocket`
- [ChatWebSocketTest:81](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L81) `stranger and anonymous handshakes are refused without data`
- [ChatWebSocketTest:101](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L101) `reconnect with after receives missed messages once without duplicates`
- [ChatWebSocketTest:158](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L158) `message of another task is not delivered`
- [ChatWebSocketTest:195](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L195) `closed task produces no websocket event`
- [ChatWebSocketTest:226](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L226) `revoked task access closes socket on next event`
- [ChatWebSocketTest:252](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L252) `logout closes socket on next event`
- [ChatWebSocketTest:279](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L279) `deactivated user closes socket on next event`
- [ChatWebSocketTest:309](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L309) `expired session closes socket on next event`
- [ChatWebSocketTest:335](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L335) `websocket upgrade is allowed for configured origin and refused otherwise`
- [ChatWebSocketTest:591](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L591) setup
- [ChatWebSocketTest:597](../../server/src/test/kotlin/org/example/project/ChatWebSocketTest.kt#L597) tearDown

## [ChatWorkspaceRoutesTest:1](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L1)

- [ChatWorkspaceRoutesTest:28](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L28) reset
- [ChatWorkspaceRoutesTest:33](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L33) `chat list shows unread and mention counts and respects filters`
- [ChatWorkspaceRoutesTest:111](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L111) `mark read is monotonic and validates message belongs to task`
- [ChatWorkspaceRoutesTest:162](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L162) `mark read is allowed on closed task`
- [ChatWorkspaceRoutesTest:181](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L181) `reply requires message of the same task`
- [ChatWorkspaceRoutesTest:218](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L218) `reply to revoked message exposes only tombstone preview`
- [ChatWorkspaceRoutesTest:249](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L249) `removed participant cannot edit after access revocation and no event is written`
- [ChatWorkspaceRoutesTest:280](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L280) `reactions toggle idempotently and respect rights`
- [ChatWorkspaceRoutesTest:334](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L334) `dialog pin orders list and filters pinned`
- [ChatWorkspaceRoutesTest:377](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L377) `chat search finds content only for readers`
- [ChatWorkspaceRoutesTest:411](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L411) `task message edit and revoke require author version and hide revoked content`
- [ChatWorkspaceRoutesTest:517](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L517) `task forward checks both tasks preserves source and is idempotent`
- [ChatWorkspaceRoutesTest:591](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L591) `closed and cancelled tasks reject every mutating task chat command but allow reads`
- [ChatWorkspaceRoutesTest:825](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L825) setup
- [ChatWorkspaceRoutesTest:831](../../server/src/test/kotlin/org/example/project/ChatWorkspaceRoutesTest.kt#L831) tearDown

## [ChatWorkspaceWebSocketTest:1](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L1)

- [ChatWorkspaceWebSocketTest:46](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L46) reset
- [ChatWorkspaceWebSocketTest:51](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L51) `reaction read and pin events are delivered to connected participant`
- [ChatWorkspaceWebSocketTest:122](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L122) `concurrent edit and reaction after replay are both delivered with increasing event ids`
- [ChatWorkspaceWebSocketTest:149](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L149) `typing action is broadcast to other sockets with throttle`
- [ChatWorkspaceWebSocketTest:176](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L176) `revoked access closes socket on workspace event`
- [ChatWorkspaceWebSocketTest:199](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L199) `afterEvent replays durable lifecycle in order with viewer reactions and tombstones`
- [ChatWorkspaceWebSocketTest:237](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L237) `closed task rejects typing while read replay remains available`
- [ChatWorkspaceWebSocketTest:256](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L256) `legacy after cursor still replays only newer message envelopes`
- [ChatWorkspaceWebSocketTest:276](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L276) `overflow unblocks ordered command and idempotent retry with explicit signal`
- [ChatWorkspaceWebSocketTest:323](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L323) `event published during replay is delivered once in event id order`
- [ChatWorkspaceWebSocketTest:532](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L532) setup
- [ChatWorkspaceWebSocketTest:538](../../server/src/test/kotlin/org/example/project/ChatWorkspaceWebSocketTest.kt#L538) tearDown

## [ContractCalendarTest:1](../../server/src/test/kotlin/org/example/project/ContractCalendarTest.kt#L1)

- [ContractCalendarTest:15](../../server/src/test/kotlin/org/example/project/ContractCalendarTest.kt#L15) warningIncludesTodayAndExactThreshold
- [ContractCalendarTest:24](../../server/src/test/kotlin/org/example/project/ContractCalendarTest.kt#L24) roundHalfUpAndValidateNorms

## [ConversationExperienceRoutesTest:1](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L1)

- [ConversationExperienceRoutesTest:25](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L25) reset
- [ConversationExperienceRoutesTest:30](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L30) `reply mentions and reaction toggle stay inside the conversation`
- [ConversationExperienceRoutesTest:95](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L95) `read cursor is monotonic and history reports readByCount`
- [ConversationExperienceRoutesTest:134](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L134) `search escapes ILIKE symbols paginates and hides stranger content`
- [ConversationExperienceRoutesTest:174](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L174) `edit stores revision detects conflicts and revoke keeps tombstone and audit`
- [ConversationExperienceRoutesTest:231](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L231) `forward independently checks source and target and rejects TASK`
- [ConversationExperienceRoutesTest:284](../../server/src/test/kotlin/org/example/project/ConversationExperienceRoutesTest.kt#L284) `project owner and member retain extended message access`

## [ConversationMessengerContractTest:1](../../server/src/test/kotlin/org/example/project/ConversationMessengerContractTest.kt#L1)

- [ConversationMessengerContractTest:34](../../server/src/test/kotlin/org/example/project/ConversationMessengerContractTest.kt#L34) reset
- [ConversationMessengerContractTest:39](../../server/src/test/kotlin/org/example/project/ConversationMessengerContractTest.kt#L39) `pin and unpin return pinned list publish websocket event check access and validate message`
- [ConversationMessengerContractTest:94](../../server/src/test/kotlin/org/example/project/ConversationMessengerContractTest.kt#L94) `threads work across direct group channel and project update count are idempotent and emit websocket event`
- [ConversationMessengerContractTest:167](../../server/src/test/kotlin/org/example/project/ConversationMessengerContractTest.kt#L167) `admin without project membership can access and participate in project chat while read_any only is read only`

## [ConversationRoutesTest:1](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L1)

- [ConversationRoutesTest:27](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L27) reset
- [ConversationRoutesTest:32](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L32) `direct conversation is created once per user pair`
- [ConversationRoutesTest:69](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L69) `direct conversation validates members`
- [ConversationRoutesTest:95](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L95) `group conversation requires title and other active members`
- [ConversationRoutesTest:132](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L132) `foreign conversation access is denied without data`
- [ConversationRoutesTest:159](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L159) `message send is idempotent and visible to participants`
- [ConversationRoutesTest:196](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L196) `project chat ensure is idempotent and restricted to members`
- [ConversationRoutesTest:232](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L232) `removed project member loses project chat access`
- [ConversationRoutesTest:260](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L260) `conversation message creates neutral notifications for recipients only`
- [ConversationRoutesTest:309](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L309) `project chat message notifies current project members except author`
- [ConversationRoutesTest:355](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L355) `project owner keeps chat access without project_members row`
- [ConversationRoutesTest:548](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L548) setup
- [ConversationRoutesTest:554](../../server/src/test/kotlin/org/example/project/ConversationRoutesTest.kt#L554) tearDown

## [ConversationWebSocketTest:1](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L1)

- [ConversationWebSocketTest:48](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L48) reset
- [ConversationWebSocketTest:53](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L53) `forwarded task reaches recipient without opening chat and versions recover missed events`
- [ConversationWebSocketTest:61](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L61) versions
- [ConversationWebSocketTest:94](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L94) `participant receives new conversation message over websocket`
- [ConversationWebSocketTest:123](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L123) `stranger and anonymous handshakes are refused without data`
- [ConversationWebSocketTest:142](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L142) `reconnect with after receives missed messages once without duplicates`
- [ConversationWebSocketTest:193](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L193) `message of another conversation is not delivered`
- [ConversationWebSocketTest:212](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L212) `removed project member closes project chat socket on next event`
- [ConversationWebSocketTest:231](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L231) `repeated message with same idempotency key publishes once`
- [ConversationWebSocketTest:253](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L253) `edited revoked reaction read and typing events are typed and authorized`
- [ConversationWebSocketTest:296](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L296) `afterEvent replays missed edited reaction read and revoked without old content`
- [ConversationWebSocketTest:337](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L337) `reaction reactedByMe is hydrated independently for each websocket viewer`
- [ConversationWebSocketTest:364](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L364) `concurrent commands after replay publish both durable events in id order`
- [ConversationWebSocketTest:389](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L389) `typing action is throttled and broadcast with current access`
- [ConversationWebSocketTest:412](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L412) `event bus applies backpressure without dropping events beyond buffer capacity`
- [ConversationWebSocketTest:630](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L630) setup
- [ConversationWebSocketTest:636](../../server/src/test/kotlin/org/example/project/ConversationWebSocketTest.kt#L636) tearDown

## [DemandRoutesTest:1](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L1)

- [DemandRoutesTest:26](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L26) reset
- [DemandRoutesTest:32](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L32) `procurement reserves available stock and leaves shortage`
- [DemandRoutesTest:55](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L55) `procurement does not reserve stock in temporary location`
- [DemandRoutesTest:81](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L81) `create manual demand starts approved and can be cancelled`
- [DemandRoutesTest:106](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L106) `creation idempotency is scoped to user and request content`
- [DemandRoutesTest:119](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L119) send
- [DemandRoutesTest:141](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L141) `create demand from approved bom revision`
- [DemandRoutesTest:185](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L185) `coverage preview shows stock and reservations`
- [DemandRoutesTest:219](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L219) `non member cannot access project demand`
- [DemandRoutesTest:248](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L248) `warehouse read permission does not reveal unrelated project overview`
- [DemandRoutesTest:637](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L637) setup
- [DemandRoutesTest:643](../../server/src/test/kotlin/org/example/project/DemandRoutesTest.kt#L643) tearDown

## [DemandStreamlinedFlowRoutesTest:1](../../server/src/test/kotlin/org/example/project/DemandStreamlinedFlowRoutesTest.kt#L1)

- [DemandStreamlinedFlowRoutesTest:47](../../server/src/test/kotlin/org/example/project/DemandStreamlinedFlowRoutesTest.kt#L47) reset
- [DemandStreamlinedFlowRoutesTest:52](../../server/src/test/kotlin/org/example/project/DemandStreamlinedFlowRoutesTest.kt#L52) `full 6-step streamlined demand to warehouse receipt flow`
- [DemandStreamlinedFlowRoutesTest:301](../../server/src/test/kotlin/org/example/project/DemandStreamlinedFlowRoutesTest.kt#L301) `mark purchase order paid directly transitions draft order to sent and sets paid fields`
- [DemandStreamlinedFlowRoutesTest:500](../../server/src/test/kotlin/org/example/project/DemandStreamlinedFlowRoutesTest.kt#L500) setup
- [DemandStreamlinedFlowRoutesTest:504](../../server/src/test/kotlin/org/example/project/DemandStreamlinedFlowRoutesTest.kt#L504) teardown

## [DmsSchemaTest:1](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L1)

- [DmsSchemaTest:25](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L25) init
- [DmsSchemaTest:31](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L31) destroy
- [DmsSchemaTest:37](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L37) reset
- [DmsSchemaTest:51](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L51) `document version is unique within card and current version belongs to the same card`
- [DmsSchemaTest:83](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L83) `approved version content is immutable and file storage is append-only`
- [DmsSchemaTest:137](../../server/src/test/kotlin/org/example/project/DmsSchemaTest.kt#L137) `document link must reference exactly one existing entity`

## [DocumentRoutesTest:1](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L1)

- [DocumentRoutesTest:37](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L37) reset
- [DocumentRoutesTest:56](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L56) `owner creates document and uploads first version`
- [DocumentRoutesTest:91](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L91) `confidential document does not leak to stranger`
- [DocumentRoutesTest:116](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L116) `download requires independent download right and is audited`
- [DocumentRoutesTest:155](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L155) `slow first upload needs a reason if another version finishes first`
- [DocumentRoutesTest:178](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L178) `replacement requires reason and old version stays downloadable`
- [DocumentRoutesTest:206](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L206) `approve requires documents approve permission and optimistic version`
- [DocumentRoutesTest:252](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L252) `activation replaces previous active version atomically`
- [DocumentRoutesTest:312](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L312) `cancelled draft cannot be approved`
- [DocumentRoutesTest:342](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L342) `links validate target existence and access`
- [DocumentRoutesTest:401](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L401) `update card requires manage right and optimistic version`
- [DocumentRoutesTest:439](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L439) `unsupported extension is rejected for document upload`
- [DocumentRoutesTest:679](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L679) setup
- [DocumentRoutesTest:690](../../server/src/test/kotlin/org/example/project/DocumentRoutesTest.kt#L690) tearDown

## [ErpFullScenariosTest:1](../../server/src/test/kotlin/org/example/project/ErpFullScenariosTest.kt#L1)

- [ErpFullScenariosTest:27](../../server/src/test/kotlin/org/example/project/ErpFullScenariosTest.kt#L27) setupDb
- [ErpFullScenariosTest:33](../../server/src/test/kotlin/org/example/project/ErpFullScenariosTest.kt#L33) teardownDb
- [ErpFullScenariosTest:39](../../server/src/test/kotlin/org/example/project/ErpFullScenariosTest.kt#L39) reset
- [ErpFullScenariosTest:44](../../server/src/test/kotlin/org/example/project/ErpFullScenariosTest.kt#L44) `health openapi executive queues and crm flow work end to end`

## [ErpMutationEventPluginTest:1](../../server/src/test/kotlin/org/example/project/ErpMutationEventPluginTest.kt#L1)

- [ErpMutationEventPluginTest:23](../../server/src/test/kotlin/org/example/project/ErpMutationEventPluginTest.kt#L23) `versions advance without subscribers and remain scoped across domain changes`
- [ErpMutationEventPluginTest:40](../../server/src/test/kotlin/org/example/project/ErpMutationEventPluginTest.kt#L40) `project child routes and procurement publish invalidations`
- [ErpMutationEventPluginTest:63](../../server/src/test/kotlin/org/example/project/ErpMutationEventPluginTest.kt#L63) `replayed idempotent command does not publish duplicate realtime event`

## [MessageRateLimiterTest:1](../../server/src/test/kotlin/org/example/project/MessageRateLimiterTest.kt#L1)

- [MessageRateLimiterTest:12](../../server/src/test/kotlin/org/example/project/MessageRateLimiterTest.kt#L12) `limits each user and chat independently within a fixed window`
- [MessageRateLimiterTest:30](../../server/src/test/kotlin/org/example/project/MessageRateLimiterTest.kt#L30) `expired windows are removed when new keys arrive`

## [NomenclatureCardRoutesTest:1](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L1)

- [NomenclatureCardRoutesTest:31](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L31) reset
- [NomenclatureCardRoutesTest:36](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L36) `card summarises stock by single rule and suggests demand`
- [NomenclatureCardRoutesTest:106](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L106) `update card saves attributes warehouses category and product link with audit`
- [NomenclatureCardRoutesTest:204](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L204) `categories reject cycles duplicates and archived parents`
- [NomenclatureCardRoutesTest:238](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L238) `usage lists blockers and archive explains them`
- [NomenclatureCardRoutesTest:268](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L268) `movements are paginated filtered and feed stock history`
- [NomenclatureCardRoutesTest:298](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L298) `analogs keep approval flag reject duplicates and can be removed`
- [NomenclatureCardRoutesTest:344](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L344) `reader sees every tab but cannot change the card`
- [NomenclatureCardRoutesTest:380](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L380) `keeper uploads a photo and it is counted on the card`
- [NomenclatureCardRoutesTest:641](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L641) setup
- [NomenclatureCardRoutesTest:647](../../server/src/test/kotlin/org/example/project/NomenclatureCardRoutesTest.kt#L647) tearDown

## [NotificationRoutesTest:1](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L1)

- [NotificationRoutesTest:29](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L29) reset
- [NotificationRoutesTest:34](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L34) `notification history respects both cursor bounds across pages`
- [NotificationRoutesTest:44](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L44) page
- [NotificationRoutesTest:58](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L58) `new user message creates notification for other participant only`
- [NotificationRoutesTest:108](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L108) `notification list is accessible only to owner`
- [NotificationRoutesTest:150](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L150) `mark read is idempotent`
- [NotificationRoutesTest:189](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L189) `foreign notification is not accessible`
- [NotificationRoutesTest:226](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L226) `project member without participant record gets no notification`
- [NotificationRoutesTest:264](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L264) `system event creates no notifications`
- [NotificationRoutesTest:490](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L490) setup
- [NotificationRoutesTest:501](../../server/src/test/kotlin/org/example/project/NotificationRoutesTest.kt#L501) tearDown

## [NotificationWebSocketTest:1](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L1)

- [NotificationWebSocketTest:41](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L41) reset
- [NotificationWebSocketTest:46](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L46) `participant receives notification over websocket when another participant writes`
- [NotificationWebSocketTest:90](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L90) `other users do not receive foreign notification events`
- [NotificationWebSocketTest:130](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L130) `reconnect with after receives missed notifications once without duplicates`
- [NotificationWebSocketTest:180](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L180) `anonymous and foreign origin handshakes are refused`
- [NotificationWebSocketTest:210](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L210) `logout closes socket on next event`
- [NotificationWebSocketTest:239](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L239) `repeated message with same idempotency key publishes notification once`
- [NotificationWebSocketTest:457](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L457) setup
- [NotificationWebSocketTest:463](../../server/src/test/kotlin/org/example/project/NotificationWebSocketTest.kt#L463) tearDown

## [PresenceRegistryTest:1](../../server/src/test/kotlin/org/example/project/PresenceRegistryTest.kt#L1)

- [PresenceRegistryTest:11](../../server/src/test/kotlin/org/example/project/PresenceRegistryTest.kt#L11) reconnectInvalidatesOldExpiryAndOnlyLastTabCanGoOffline

## [ProductionConfigTest:1](../../server/src/test/kotlin/org/example/project/ProductionConfigTest.kt#L1)

- [ProductionConfigTest:17](../../server/src/test/kotlin/org/example/project/ProductionConfigTest.kt#L17) `production requires secure session cookies and explicit HTTPS origins`

## [ProductionExtrasRoutesTest:1](../../server/src/test/kotlin/org/example/project/ProductionExtrasRoutesTest.kt#L1)

- [ProductionExtrasRoutesTest:14](../../server/src/test/kotlin/org/example/project/ProductionExtrasRoutesTest.kt#L14) reset
- [ProductionExtrasRoutesTest:17](../../server/src/test/kotlin/org/example/project/ProductionExtrasRoutesTest.kt#L17) `material initialization uses nested BOM quantities`
- [ProductionExtrasRoutesTest:24](../../server/src/test/kotlin/org/example/project/ProductionExtrasRoutesTest.kt#L24) `only active reservations can be consumed and released ones can be replaced`
- [ProductionExtrasRoutesTest:77](../../server/src/test/kotlin/org/example/project/ProductionExtrasRoutesTest.kt#L77) component

## [ProductionRoutesTest:1](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L1)

- [ProductionRoutesTest:27](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L27) reset
- [ProductionRoutesTest:33](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L33) `production order lifecycle creates instances on completion`
- [ProductionRoutesTest:174](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L174) `production order requires approved or active revision of the same model`
- [ProductionRoutesTest:198](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L198) `hold and resume keep the order in progress flow`
- [ProductionRoutesTest:229](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L229) `stale version is rejected with conflict`
- [ProductionRoutesTest:253](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L253) `production endpoints require production permission`
- [ProductionRoutesTest:508](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L508) setup
- [ProductionRoutesTest:514](../../server/src/test/kotlin/org/example/project/ProductionRoutesTest.kt#L514) teardown

## [ProductionSchemaTest:1](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L1)

- [ProductionSchemaTest:31](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L31) init
- [ProductionSchemaTest:37](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L37) reset
- [ProductionSchemaTest:54](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L54) `production order requires APPROVED or ACTIVE BOM revision`
- [ProductionSchemaTest:72](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L72) `instance serial number is unique and test result is immutable`
- [ProductionSchemaTest:100](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L100) `remark blocks shipment explicitly`
- [ProductionSchemaTest:126](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L126) `nonconformity lifecycle history is append-only`
- [ProductionSchemaTest:148](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L148) `technical decision is separate from execution and immutable after made`
- [ProductionSchemaTest:192](../../server/src/test/kotlin/org/example/project/ProductionSchemaTest.kt#L192) `only one test can supersede a given test`

## [ProjectBomArchitectureSchemaTest:1](../../server/src/test/kotlin/org/example/project/ProjectBomArchitectureSchemaTest.kt#L1)

- [ProjectBomArchitectureSchemaTest:23](../../server/src/test/kotlin/org/example/project/ProjectBomArchitectureSchemaTest.kt#L23) init
- [ProjectBomArchitectureSchemaTest:29](../../server/src/test/kotlin/org/example/project/ProjectBomArchitectureSchemaTest.kt#L29) `project can link a reusable model and its approved BOM revision only`

## [ProjectPlanRoutesTest:1](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L1)

- [ProjectPlanRoutesTest:49](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L49) reset
- [ProjectPlanRoutesTest:54](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L54) `stages are numbered and follow the start-complete flow`
- [ProjectPlanRoutesTest:110](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L110) `stage cancel requires a reason`
- [ProjectPlanRoutesTest:132](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L132) `milestones belong to project stage and record actual date`
- [ProjectPlanRoutesTest:185](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L185) `risk closure requires an outcome`
- [ProjectPlanRoutesTest:236](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L236) `risk task link must belong to the project`
- [ProjectPlanRoutesTest:262](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L262) `plan summary counts real values without percentages`
- [ProjectPlanRoutesTest:313](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L313) `member reads the plan but only owner changes it`
- [ProjectPlanRoutesTest:562](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L562) setup
- [ProjectPlanRoutesTest:566](../../server/src/test/kotlin/org/example/project/ProjectPlanRoutesTest.kt#L566) teardown

## [ProjectRoutesTest:1](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L1)

- [ProjectRoutesTest:28](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L28) reset
- [ProjectRoutesTest:33](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L33) `analytics CSV protects project names and requires global read`
- [ProjectRoutesTest:57](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L57) `create project draft and open it`
- [ProjectRoutesTest:103](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L103) `opening requires valid dates and saves them with the status change`
- [ProjectRoutesTest:134](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L134) openWithDates
- [ProjectRoutesTest:148](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L148) `non member cannot see project`
- [ProjectRoutesTest:174](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L174) `adding member grants read access`
- [ProjectRoutesTest:214](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L214) `removing member revokes read access`
- [ProjectRoutesTest:250](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L250) `regular member cannot open project`
- [ProjectRoutesTest:288](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L288) `close checks version writes audit and forbids new project tasks`
- [ProjectRoutesTest:350](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L350) `project with unfinished task cannot be closed`
- [ProjectRoutesTest:394](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L394) `project with unfinished production order cannot be closed`
- [ProjectRoutesTest:445](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L445) `project with unfinished purchase order cannot be closed after demand is covered`
- [ProjectRoutesTest:504](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L504) `contract schedule requires authentication and starts empty`
- [ProjectRoutesTest:515](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L515) `contract milestones match the spreadsheet and protect reports and revisions`
- [ProjectRoutesTest:522](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L522) submit
- [ProjectRoutesTest:566](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L566) `contract alerts files and automatic supply production shipment require complete evidence`
- [ProjectRoutesTest:577](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L577) create
- [ProjectRoutesTest:625](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L625) report
- [ProjectRoutesTest:633](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L633) refresh
- [ProjectRoutesTest:785](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L785) setup
- [ProjectRoutesTest:796](../../server/src/test/kotlin/org/example/project/ProjectRoutesTest.kt#L796) tearDown

## [ProjectTabsRoutesTest:1](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L1)

- [ProjectTabsRoutesTest:42](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L42) reset
- [ProjectTabsRoutesTest:47](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L47) `summary counts real related records`
- [ProjectTabsRoutesTest:88](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L88) `project tasks are filtered on server by project and status`
- [ProjectTabsRoutesTest:120](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L120) `non member cannot read project tabs`
- [ProjectTabsRoutesTest:142](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L142) `project read any opens every tab without demand permission`
- [ProjectTabsRoutesTest:167](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L167) `history contains real audit events and is ordered newest first`
- [ProjectTabsRoutesTest:201](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L201) `demands tab returns only project demands`
- [ProjectTabsRoutesTest:252](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L252) `documents tab returns documents linked to the project`
- [ProjectTabsRoutesTest:532](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L532) setup
- [ProjectTabsRoutesTest:536](../../server/src/test/kotlin/org/example/project/ProjectTabsRoutesTest.kt#L536) teardown

## [PurchaseOrderRoutesTest:1](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L1)

- [PurchaseOrderRoutesTest:48](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L48) reset
- [PurchaseOrderRoutesTest:53](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L53) `order lifecycle with partial deliveries`
- [PurchaseOrderRoutesTest:168](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L168) `approval route only accepts pending purchase orders`
- [PurchaseOrderRoutesTest:246](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L246) `order cannot be created from an offer that is not selected`
- [PurchaseOrderRoutesTest:270](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L270) `order cannot be created twice for the same offer`
- [PurchaseOrderRoutesTest:300](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L300) `order creation rejects repeated offer lines`
- [PurchaseOrderRoutesTest:324](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L324) `order update rejects repeated order lines without changing quantity or version`
- [PurchaseOrderRoutesTest:348](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L348) `significant change after approval requires reapproval`
- [PurchaseOrderRoutesTest:420](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L420) `order creation is idempotent and rejects a different body`
- [PurchaseOrderRoutesTest:450](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L450) `cancel order requires a reason and blocks deliveries`
- [PurchaseOrderRoutesTest:492](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L492) `purchase order endpoints require permissions`
- [PurchaseOrderRoutesTest:918](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L918) setup
- [PurchaseOrderRoutesTest:922](../../server/src/test/kotlin/org/example/project/PurchaseOrderRoutesTest.kt#L922) teardown

## [PushRoutesTest:1](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L1)

- [PushRoutesTest:52](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L52) reset
- [PushRoutesTest:57](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L57) `public key endpoint reports disabled without VAPID`
- [PushRoutesTest:70](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L70) `subscriptions require authentication and valid browser endpoint`
- [PushRoutesTest:96](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L96) `unsubscribe is owner only by id and endpoint`
- [PushRoutesTest:130](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L130) `notification survives push transport failure`
- [PushRoutesTest:150](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L150) `404 from provider removes subscription after notification commit`
- [PushRoutesTest:303](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L303) setup
- [PushRoutesTest:309](../../server/src/test/kotlin/org/example/project/PushRoutesTest.kt#L309) tearDown

## [PushServiceTest:1](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L1)

- [PushServiceTest:25](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L25) `payload contains only category and event id`
- [PushServiceTest:44](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L44) `disabled service is explicit and does not send`
- [PushServiceTest:55](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L55) `gone subscriptions are deleted after 404 and 410`
- [PushServiceTest:69](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L69) `temporary push failure does not throw or delete subscription`
- [PushServiceTest:81](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L81) `transport exception does not escape notification collector`
- [PushServiceTest:93](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L93) `only HTTPS browser push hosts are accepted`
- [PushServiceTest:123](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L123) `configured allowlist cannot enable private endpoints`
- [PushServiceTest:136](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L136) `endpoint cannot be reassigned to another owner`
- [PushServiceTest:193](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L193) subscription
- [PushServiceTest:201](../../server/src/test/kotlin/org/example/project/PushServiceTest.kt#L201) notificationEvent

## [ReceiptRoutesTest:1](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L1)

- [ReceiptRoutesTest:59](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L59) reset
- [ReceiptRoutesTest:64](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L64) `initial stock receipt posts stock only after posting`
- [ReceiptRoutesTest:90](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L90) `quality control accepts equal quantities with different decimal scales`
- [ReceiptRoutesTest:104](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L104) inspect
- [ReceiptRoutesTest:119](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L119) `concurrent quality inspections persist only the winning result`
- [ReceiptRoutesTest:127](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L127) readQc
- [ReceiptRoutesTest:144](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L144) `quality control requires each receipt line exactly once`
- [ReceiptRoutesTest:157](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L157) readQc
- [ReceiptRoutesTest:160](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L160) inspect
- [ReceiptRoutesTest:174](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L174) `purchase order receipt reduces expected remainder and supports partial acceptance`
- [ReceiptRoutesTest:254](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L254) `delivery receipt derives order and enforces ordered quantity`
- [ReceiptRoutesTest:310](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L310) `receipt without source document is rejected for order and invoice`
- [ReceiptRoutesTest:341](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L341) `discrepancy without reason is rejected and surplus is recorded`
- [ReceiptRoutesTest:386](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L386) `late order link does not create stock twice`
- [ReceiptRoutesTest:471](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L471) `receipt registration requires permissions`
- [ReceiptRoutesTest:939](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L939) setup
- [ReceiptRoutesTest:943](../../server/src/test/kotlin/org/example/project/ReceiptRoutesTest.kt#L943) teardown

## [RoleRoutesTest:1](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L1)

- [RoleRoutesTest:29](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L29) reset
- [RoleRoutesTest:34](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L34) `admin updates role and replaces permission set`
- [RoleRoutesTest:70](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L70) `update role with duplicate code returns validation error`
- [RoleRoutesTest:84](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L84) `delete unused role succeeds`
- [RoleRoutesTest:97](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L97) `delete role assigned to user is rejected`
- [RoleRoutesTest:116](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L116) `user without roles update and delete permissions is forbidden`
- [RoleRoutesTest:244](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L244) setup
- [RoleRoutesTest:250](../../server/src/test/kotlin/org/example/project/RoleRoutesTest.kt#L250) tearDown

## [SearchRoutesTest:1](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L1)

- [SearchRoutesTest:27](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L27) reset
- [SearchRoutesTest:32](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L32) `project member finds project and stranger gets no leak`
- [SearchRoutesTest:65](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L65) `projects read_any sees any project`
- [SearchRoutesTest:85](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L85) `task access by direct role and participant, stranger gets nothing`
- [SearchRoutesTest:120](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L120) `department employee sees department task, outsider does not`
- [SearchRoutesTest:150](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L150) `project member sees project task without participant record`
- [SearchRoutesTest:181](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L181) `tasks read_any sees any task`
- [SearchRoutesTest:209](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L209) `users group requires users read_any`
- [SearchRoutesTest:230](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L230) `grouping and per group limit with hasMore`
- [SearchRoutesTest:276](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L276) `blank or missing query is rejected`
- [SearchRoutesTest:500](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L500) setup
- [SearchRoutesTest:511](../../server/src/test/kotlin/org/example/project/SearchRoutesTest.kt#L511) tearDown

## [SmokeApiRobustnessTest:1](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L1)

- [SmokeApiRobustnessTest:34](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L34) path
- [SmokeApiRobustnessTest:39](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L39) `every endpoint rejects bad input without server errors`
- [SmokeApiRobustnessTest:150](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L150) reset
- [SmokeApiRobustnessTest:190](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L190) knownDefect
- [SmokeApiRobustnessTest:200](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L200) setup
- [SmokeApiRobustnessTest:204](../../server/src/test/kotlin/org/example/project/smoke/SmokeApiRobustnessTest.kt#L204) teardown

## [SmokeRealScenariosTest:1](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L1)

- [SmokeRealScenariosTest:36](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L36) `procurement cycle from demand to stock is visible on every related tab`
- [SmokeRealScenariosTest:207](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L207) `storekeeper shift reservation issue and return keep balances consistent`
- [SmokeRealScenariosTest:295](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L295) `project task with chat notifications and summary for members only`
- [SmokeRealScenariosTest:373](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L373) `bom drives demand and production order materials`
- [SmokeRealScenariosTest:471](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L471) `admin offboarding and permission changes take effect immediately`
- [SmokeRealScenariosTest:508](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L508) `ordinary employee sees only own data across tabs`
- [SmokeRealScenariosTest:541](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L541) `audit findings on extras endpoints are reproducible`
- [SmokeRealScenariosTest:643](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L643) reset
- [SmokeRealScenariosTest:648](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L648) setup
- [SmokeRealScenariosTest:652](../../server/src/test/kotlin/org/example/project/smoke/SmokeRealScenariosTest.kt#L652) teardown

## [SupplierInvoiceRoutesTest:1](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L1)

- [SupplierInvoiceRoutesTest:56](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L56) `procurement invoice flows into a warehouse receipt that the storekeeper accepts and posts`
- [SupplierInvoiceRoutesTest:159](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L159) `invoice cannot be registered without an uploaded invoice file`
- [SupplierInvoiceRoutesTest:181](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L181) `check blocks wrong inn excess quantity and expiry and requires a reason for price changes`
- [SupplierInvoiceRoutesTest:249](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L249) `same invoice number is unique per supplier only`
- [SupplierInvoiceRoutesTest:272](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L272) `invoice endpoints require invoice permissions`
- [SupplierInvoiceRoutesTest:414](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L414) reset
- [SupplierInvoiceRoutesTest:419](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L419) setup
- [SupplierInvoiceRoutesTest:423](../../server/src/test/kotlin/org/example/project/SupplierInvoiceRoutesTest.kt#L423) teardown

## [SupplierRoutesTest:1](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L1)

- [SupplierRoutesTest:38](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L38) reset
- [SupplierRoutesTest:43](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L43) `manage without read cannot create a claim before returning forbidden`
- [SupplierRoutesTest:59](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L59) `invalid claim filters do not silently return all claims`
- [SupplierRoutesTest:69](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L69) `supplier claim lifecycle enforces version and filtered reads`
- [SupplierRoutesTest:81](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L81) send
- [SupplierRoutesTest:94](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L94) `demand two offers comparison and initiator selection`
- [SupplierRoutesTest:229](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L229) replaySelection
- [SupplierRoutesTest:284](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L284) `late delivery warns but permits selection`
- [SupplierRoutesTest:300](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L300) `expired offer cannot be selected even if it is the cheapest`
- [SupplierRoutesTest:360](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L360) `supplier with wrong inn checksum is rejected`
- [SupplierRoutesTest:383](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L383) `supplier card keeps contacts addresses documents and verification`
- [SupplierRoutesTest:462](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L462) `rejected supplier offer cannot be selected while unverified supplier is allowed`
- [SupplierRoutesTest:546](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L546) `supplier endpoints require permissions`
- [SupplierRoutesTest:827](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L827) setup
- [SupplierRoutesTest:831](../../server/src/test/kotlin/org/example/project/SupplierRoutesTest.kt#L831) teardown

## [Supply2ImprovementsRoutesTest:1](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L1)

- [Supply2ImprovementsRoutesTest:39](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L39) reset
- [Supply2ImprovementsRoutesTest:44](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L44) `presence registry tracks online users and exposes endpoint`
- [Supply2ImprovementsRoutesTest:58](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L58) `inventory pause and resume blocks counts while paused and restores status`
- [Supply2ImprovementsRoutesTest:142](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L142) `serial calibration dates can be updated and validated`
- [Supply2ImprovementsRoutesTest:192](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L192) `supplier invoice pdf parse extracts fields`
- [Supply2ImprovementsRoutesTest:233](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L233) up
- [Supply2ImprovementsRoutesTest:239](../../server/src/test/kotlin/org/example/project/Supply2ImprovementsRoutesTest.kt#L239) down

## [TaskRoutesTest:1](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L1)

- [TaskRoutesTest:28](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L28) reset
- [TaskRoutesTest:33](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L33) `personal task lifecycle`
- [TaskRoutesTest:80](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L80) `project task visible only to project members`
- [TaskRoutesTest:127](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L127) `reviewed task acceptance flow`
- [TaskRoutesTest:208](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L208) `department task visible to department employees read only`
- [TaskRoutesTest:265](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L265) `block and unblock task`
- [TaskRoutesTest:297](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L297) `reviewed task requires reviewer and criteria`
- [TaskRoutesTest:351](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L351) `start requires due date`
- [TaskRoutesTest:381](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L381) `concurrent modification detected`
- [TaskRoutesTest:407](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L407) `accept performs real transition and stale version fails`
- [TaskRoutesTest:441](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L441) `assignee becomes participant and gets task chat access`
- [TaskRoutesTest:485](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L485) `block requires unblock responsible`
- [TaskRoutesTest:519](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L519) `unblock restores status before block`
- [TaskRoutesTest:862](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L862) setup
- [TaskRoutesTest:873](../../server/src/test/kotlin/org/example/project/TaskRoutesTest.kt#L873) tearDown

## [TestDatabaseSafetyTest:1](../../server/src/test/kotlin/org/example/project/TestDatabaseSafetyTest.kt#L1)

- [TestDatabaseSafetyTest:8](../../server/src/test/kotlin/org/example/project/TestDatabaseSafetyTest.kt#L8) `only dedicated local test databases may be reset`

## [UnifiedChatRoutesTest:1](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L1)

- [UnifiedChatRoutesTest:27](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L27) reset
- [UnifiedChatRoutesTest:32](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L32) `workspace combines all kinds with metadata previews counters and deterministic order`
- [UnifiedChatRoutesTest:99](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L99) `workspace cursor pages have no duplicates or omissions and limits are bounded`
- [UnifiedChatRoutesTest:136](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L136) `dialog state is per user archive is opt in and no op creates no audit or event`
- [UnifiedChatRoutesTest:179](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L179) `mixed workspace pagination is stable across pin phase and equal activity ties`
- [UnifiedChatRoutesTest:230](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L230) `task mute archive is per user and observer cannot pin without write`
- [UnifiedChatRoutesTest:271](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L271) `task revoked preview is neutral and counters include only incoming after read cursor`
- [UnifiedChatRoutesTest:299](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L299) `project owner without membership cannot see project task chat but keeps project chat`
- [UnifiedChatRoutesTest:324](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L324) `live cursor excludes seen after pin unpin and activity changes`
- [UnifiedChatRoutesTest:334](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L334) state
- [UnifiedChatRoutesTest:339](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L339) next
- [UnifiedChatRoutesTest:364](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L364) `partial state updates survive concurrency and task composite request is rejected`
- [UnifiedChatRoutesTest:437](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L437) `revoked access hides every projection and closed task stays readable but not pinnable`
- [UnifiedChatRoutesTest:479](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L479) `revoked message preview is neutral and counters start after read cursor`
- [UnifiedChatRoutesTest:687](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L687) setup
- [UnifiedChatRoutesTest:693](../../server/src/test/kotlin/org/example/project/UnifiedChatRoutesTest.kt#L693) tearDown

## [WmsInventoryRoutesTest:1](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L1)

- [WmsInventoryRoutesTest:27](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L27) reset
- [WmsInventoryRoutesTest:33](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L33) `inventory fixes surplus and shortage with adjustments`
- [WmsInventoryRoutesTest:114](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L114) `shortage cannot exceed free stock`
- [WmsInventoryRoutesTest:174](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L174) `active inventory blocks a second one on the same warehouse`
- [WmsInventoryRoutesTest:187](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L187) book
- [WmsInventoryRoutesTest:220](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L220) `recount overrides an earlier count`
- [WmsInventoryRoutesTest:280](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L280) `inventory commands require wms post permission`
- [WmsInventoryRoutesTest:558](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L558) setup
- [WmsInventoryRoutesTest:564](../../server/src/test/kotlin/org/example/project/WmsInventoryRoutesTest.kt#L564) teardown

## [WmsIssueRoutesTest:1](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L1)

- [WmsIssueRoutesTest:30](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L30) reset
- [WmsIssueRoutesTest:36](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L36) `issue from reservation posts and fulfills reservation`
- [WmsIssueRoutesTest:83](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L83) `partial picking posts shortage`
- [WmsIssueRoutesTest:120](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L120) `issue without reservation requires dedicated permission`
- [WmsIssueRoutesTest:152](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L152) `reservation cannot be issued twice`
- [WmsIssueRoutesTest:182](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L182) `confirm replay via idempotency does not move stock twice`
- [WmsIssueRoutesTest:216](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L216) `idempotency key with different body is rejected`
- [WmsIssueRoutesTest:234](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L234) `concurrent confirms compete for the same free stock and only one succeeds`
- [WmsIssueRoutesTest:261](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L261) `refuse and cancel follow explicit rules`
- [WmsIssueRoutesTest:299](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L299) `return goes to quarantine and stays unavailable until inspection`
- [WmsIssueRoutesTest:346](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L346) inspect
- [WmsIssueRoutesTest:375](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L375) `partial return cannot exceed issued quantity`
- [WmsIssueRoutesTest:399](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L399) `defect inspection keeps stock unavailable`
- [WmsIssueRoutesTest:454](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L454) `inspection requires dedicated permission and read rights are enforced`
- [WmsIssueRoutesTest:904](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L904) setup
- [WmsIssueRoutesTest:910](../../server/src/test/kotlin/org/example/project/WmsIssueRoutesTest.kt#L910) tearDown

## [WmsRoutesTest:1](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L1)

- [WmsRoutesTest:28](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L28) reset
- [WmsRoutesTest:34](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L34) `receipt posts and stock becomes available`
- [WmsRoutesTest:67](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L67) `nomenclature details contain stock lots and movement journal`
- [WmsRoutesTest:141](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L141) `partial receipt posts received quantity and keeps expected`
- [WmsRoutesTest:173](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L173) `second post is rejected and stock is not duplicated`
- [WmsRoutesTest:202](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L202) `reservation for project reduces available and release restores it`
- [WmsRoutesTest:278](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L278) `reservation above available is rejected`
- [WmsRoutesTest:297](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L297) `quarantine location cannot be reserved`
- [WmsRoutesTest:316](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L316) `archived nomenclature cannot be received or reserved`
- [WmsRoutesTest:355](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L355) `receipt with unknown nomenclature or foreign location is rejected`
- [WmsRoutesTest:416](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L416) `release with wrong version or repeated release is rejected`
- [WmsRoutesTest:453](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L453) `concurrent reservations compete for the same stock and only one succeeds`
- [WmsRoutesTest:480](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L480) `wms permissions are enforced on server`
- [WmsRoutesTest:528](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L528) `receipts list returns created receipts with lines ordered by id desc`
- [WmsRoutesTest:550](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L550) `receipts list filters by warehouse and status`
- [WmsRoutesTest:590](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L590) `receipts list requires wms read permission`
- [WmsRoutesTest:885](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L885) setup
- [WmsRoutesTest:891](../../server/src/test/kotlin/org/example/project/WmsRoutesTest.kt#L891) tearDown

## [WmsTransferRoutesTest:1](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L1)

- [WmsTransferRoutesTest:31](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L31) reset
- [WmsTransferRoutesTest:37](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L37) `internal transfer moves free stock atomically`
- [WmsTransferRoutesTest:70](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L70) `internal transfer is limited to free stock`
- [WmsTransferRoutesTest:111](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L111) `quarantine and defect locations are rejected for transfers`
- [WmsTransferRoutesTest:132](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L132) `inter warehouse lifecycle keeps single availability`
- [WmsTransferRoutesTest:200](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L200) `partial receive records discrepancy and keeps remainder in transit`
- [WmsTransferRoutesTest:235](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L235) `receive above shipped quantity is rejected`
- [WmsTransferRoutesTest:260](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L260) `cancel is allowed only before shipping`
- [WmsTransferRoutesTest:295](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L295) `idempotent replay returns previous result without new movement`
- [WmsTransferRoutesTest:325](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L325) `idempotent ship replay does not move stock twice`
- [WmsTransferRoutesTest:373](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L373) `idempotency key with different body is rejected`
- [WmsTransferRoutesTest:396](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L396) `ship with wrong version is rejected`
- [WmsTransferRoutesTest:424](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L424) `concurrent ships compete for the same free stock and only one succeeds`
- [WmsTransferRoutesTest:467](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L467) `wms permissions are enforced on transfer endpoints`
- [WmsTransferRoutesTest:806](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L806) setup
- [WmsTransferRoutesTest:812](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt#L812) tearDown

## [WmsWriteOffRoutesTest:1](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L1)

- [WmsWriteOffRoutesTest:30](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L30) reset
- [WmsWriteOffRoutesTest:36](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L36) `write-off posts and decreases only free stock`
- [WmsWriteOffRoutesTest:84](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L84) `reserved stock cannot be written off`
- [WmsWriteOffRoutesTest:125](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L125) `concurrent write-offs cannot oversell free stock`
- [WmsWriteOffRoutesTest:178](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L178) `write-off over the warehouse limit requires approval route`
- [WmsWriteOffRoutesTest:291](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L291) `write-off command is idempotent`
- [WmsWriteOffRoutesTest:320](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L320) draft
- [WmsWriteOffRoutesTest:331](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L331) cancel
- [WmsWriteOffRoutesTest:349](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L349) `write-off quantities and limits must be representable without rounding`
- [WmsWriteOffRoutesTest:356](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L356) limit
- [WmsWriteOffRoutesTest:362](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L362) draft
- [WmsWriteOffRoutesTest:372](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L372) `write-off requires wms post permission`
- [WmsWriteOffRoutesTest:675](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L675) setup
- [WmsWriteOffRoutesTest:681](../../server/src/test/kotlin/org/example/project/WmsWriteOffRoutesTest.kt#L681) teardown

## [ApiServerTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ApiServerTest.kt#L1)

- [ApiServerTest:9](../../app/shared/src/commonTest/kotlin/org/example/project/ApiServerTest.kt#L9) `secure deployment keeps browser origin for HTTP and sockets`
- [ApiServerTest:18](../../app/shared/src/commonTest/kotlin/org/example/project/ApiServerTest.kt#L18) `development keeps both local server pairs`
- [ApiServerTest:24](../../app/shared/src/commonTest/kotlin/org/example/project/ApiServerTest.kt#L24) `uses the host that served the browser client`
- [ApiServerTest:29](../../app/shared/src/commonTest/kotlin/org/example/project/ApiServerTest.kt#L29) `falls back to localhost when browser hostname is absent`

## [AppRouteTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/AppRouteTest.kt#L1)

- [AppRouteTest:12](../../app/shared/src/commonTest/kotlin/org/example/project/AppRouteTest.kt#L12) parsesSectionWithAndWithoutHash
- [AppRouteTest:20](../../app/shared/src/commonTest/kotlin/org/example/project/AppRouteTest.kt#L20) parsesNomenclatureCardOnlyForWarehouse
- [AppRouteTest:28](../../app/shared/src/commonTest/kotlin/org/example/project/AppRouteTest.kt#L28) unknownOrEmptyRouteIsNull
- [AppRouteTest:35](../../app/shared/src/commonTest/kotlin/org/example/project/AppRouteTest.kt#L35) routeRoundTripsThroughHash

## [ApprovalUiLogicTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L1)

- [ApprovalUiLogicTest:26](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L26) commentRequiredForRejectAndReturnOnly
- [ApprovalUiLogicTest:33](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L33) onlyActiveRouteIsNonTerminal
- [ApprovalUiLogicTest:42](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L42) activeRouteSelectedFromList
- [ApprovalUiLogicTest:50](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L50) currentStageResolvedByStageNo
- [ApprovalUiLogicTest:62](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L62) userAssigneeOfCurrentStageCanDecide
- [ApprovalUiLogicTest:73](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L73) roleAssigneeShownOptimisticallyServerStaysSourceOfTruth
- [ApprovalUiLogicTest:91](../../app/shared/src/commonTest/kotlin/org/example/project/ApprovalUiLogicTest.kt#L91) decisionHiddenAfterOwnDecisionAndOnInactiveStages

## [BrowserNotificationContractTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/BrowserNotificationContractTest.kt#L1)

- [BrowserNotificationContractTest:14](../../app/shared/src/commonTest/kotlin/org/example/project/BrowserNotificationContractTest.kt#L14) `neutral payload allows only category and event id`
- [BrowserNotificationContractTest:23](../../app/shared/src/commonTest/kotlin/org/example/project/BrowserNotificationContractTest.kt#L23) `pending deep link extracts only positive event id`

## [ContractBoardTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ContractBoardTest.kt#L1)

- [ContractBoardTest:18](../../app/shared/src/commonTest/kotlin/org/example/project/ContractBoardTest.kt#L18) urgentFirstAndLeadIdentifiedById

## [ConversationDraftsTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L1)

- [ConversationDraftsTest:25](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L25) `draft files and scroll are restored independently for kind and id`
- [ConversationDraftsTest:45](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L45) `retry keeps key only for the same failed conversation command`
- [ConversationDraftsTest:58](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L58) `successful send clears composer only for its conversation`
- [ConversationDraftsTest:255](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L255) `late conversation repository result cannot replace newer selection`
- [ConversationDraftsTest:271](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L271) `late project repository result cannot reopen conversation after back`
- [ConversationDraftsTest:288](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L288) `failed send retries same key and success clears only its draft`
- [ConversationDraftsTest:320](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L320) `overflow reconnect calls repository with latest message and event cursors`
- [ConversationDraftsTest:352](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L352) `key changes for content reply and ordered file content changes`
- [ConversationDraftsTest:383](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L383) `success does not clear composer changed after command started`
- [ConversationDraftsTest:402](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L402) `revoke clears selection messages and sensitive local state`
- [ConversationDraftsTest:433](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L433) `old A history cannot overwrite reselected A or start second realtime`
- [ConversationDraftsTest:471](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L471) `pending attachments cannot be removed while send is in flight`
- [ConversationDraftsTest:494](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L494) `success preserves draft edited while request is pending`
- [ConversationDraftsTest:515](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L515) `selecting active conversation does not restart realtime`
- [ConversationDraftsTest:535](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L535) `whitespace only draft change keeps the same command key`
- [ConversationDraftsTest:566](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L566) `incoming task in another conversation refreshes inbox without losing the open chat`
- [ConversationDraftsTest:587](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L587) `query change invalidates cursor and blocks load more during debounce`
- [ConversationDraftsTest:607](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L607) `response for old query is ignored while new query waits for debounce`
- [ConversationDraftsTest:623](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L623) `refresh wins over in flight append and late append cannot replace fresh page`
- [ConversationDraftsTest:656](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L656) `close cancels scope clears sensitive state and ignores late response`
- [ConversationDraftsTest:684](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L684) `older search target is loaded across bounded before pages without duplicates`
- [ConversationDraftsTest:724](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L724) `initial latest and visible incoming mark read monotonically and clear list badges`
- [ConversationDraftsTest:758](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L758) `mark read error preserves loaded messages`
- [ConversationDraftsTest:780](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L780) `manual refresh access revoke performs cleanup without crash`
- [ConversationDraftsTest:804](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationDraftsTest.kt#L804) `stale query error and other chat success cannot replace current search`

## [ConversationRealtimeTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L1)

- [ConversationRealtimeTest:31](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L31) `parses conversation message envelope`
- [ConversationRealtimeTest:39](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L39) `rejects envelope of another category`
- [ConversationRealtimeTest:50](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L50) `rejects message of another conversation`
- [ConversationRealtimeTest:55](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L55) `rejects malformed payload`
- [ConversationRealtimeTest:61](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L61) `append distinct deduplicates and sorts by id`
- [ConversationRealtimeTest:68](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L68) `access termination only on 401 403 404`
- [ConversationRealtimeTest:90](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L90) `legacy envelope still parses as message event`
- [ConversationRealtimeTest:103](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L103) `lifecycle envelope of another conversation is rejected`
- [ConversationRealtimeTest:111](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L111) `edited revoked reaction read and pin merge once by event id`
- [ConversationRealtimeTest:151](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L151) `new message deduplicates reconnect replay by message and event id`
- [ConversationRealtimeTest:166](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L166) `overflow reconnect advances both cursors from delivered events`
- [ConversationRealtimeTest:192](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationRealtimeTest.kt#L192) `server event overflow close reason is classified separately`

## [ConversationUiLogicTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L1)

- [ConversationUiLogicTest:38](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L38) `wide chat workspace keeps the conversation list beside the detail pane`
- [ConversationUiLogicTest:45](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L45) `narrow chat workspace switches between list and detail`
- [ConversationUiLogicTest:53](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L53) `all server list filters have visible russian labels`
- [ConversationUiLogicTest:65](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L65) `preview contains author and readable fallback`
- [ConversationUiLogicTest:78](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L78) `badges and time are textual and not colour only`
- [ConversationUiLogicTest:86](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L86) `empty filtered list differs from no chats`
- [ConversationUiLogicTest:103](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L103) `employee search uses full name and does not mutate selection`
- [ConversationUiLogicTest:115](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L115) `dialog state success updates only matching record and preserves server order`
- [ConversationUiLogicTest:128](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L128) `server ordering is not replaced by local kind sorting`
- [ConversationUiLogicTest:148](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L148) `direct chat without title shows the other member name`
- [ConversationUiLogicTest:161](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L161) `explicit title wins over members`
- [ConversationUiLogicTest:167](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L167) `fallback titles for empty direct group and project chats`
- [ConversationUiLogicTest:174](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L174) `chat destination is visible to every user`
- [ConversationUiLogicTest:180](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L180) `multi file draft keeps all selections and removes only requested file`
- [ConversationUiLogicTest:194](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUiLogicTest.kt#L194) `success of first task command does not clear second signature key`

## [ConversationUnifiedListTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L1)

- [ConversationUnifiedListTest:65](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L65) `virtual task conversation uses negative id and task chat coordinates`
- [ConversationUnifiedListTest:77](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L77) `closed task chat is read only even for participant`
- [ConversationUnifiedListTest:84](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L84) `observer cannot write but write_any can`
- [ConversationUnifiedListTest:91](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L91) `virtual project conversation carries project id and members`
- [ConversationUnifiedListTest:113](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L113) `task chat message maps to conversation message with negative conversation id`
- [ConversationUnifiedListTest:131](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L131) `conversation keys do not collide across kinds`
- [ConversationUnifiedListTest:138](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L138) `late response guard checks id and kind`
- [ConversationUnifiedListTest:147](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L147) `disposition safe file name strips quotes slashes and newlines`
- [ConversationUnifiedListTest:154](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L154) `message path keeps virtual task id sign handling in one place`
- [ConversationUnifiedListTest:160](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L160) `attachment size formatting`
- [ConversationUnifiedListTest:179](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L179) `workspace item maps task to virtual id without losing server task id`
- [ConversationUnifiedListTest:187](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L187) `workspace pages append by stable kind and id without duplicates`
- [ConversationUnifiedListTest:198](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L198) `revoked preview never falls back to old message text`
- [ConversationUnifiedListTest:269](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L269) `workspace query cursor and state body use server contract`
- [ConversationUnifiedListTest:301](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L301) `virtual task rich operations use task routes and preserve returned fields`
- [ConversationUnifiedListTest:338](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L338) `multipart sends every pending file under files part`
- [ConversationUnifiedListTest:360](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L360) `positive task id with explicit kind never uses conversations routes`
- [ConversationUnifiedListTest:382](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L382) `task and conversation forward read use their own endpoints`
- [ConversationUnifiedListTest:430](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L430) `conversation execute propagates cancellation`
- [ConversationUnifiedListTest:438](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L438) `chat execute and executeEmpty propagate cancellation`
- [ConversationUnifiedListTest:453](../../app/shared/src/commonTest/kotlin/org/example/project/ConversationUnifiedListTest.kt#L453) `executeEmpty propagates cancellation thrown while reading error body`

## [DemandCurrencyTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/DemandCurrencyTest.kt#L1)

- [DemandCurrencyTest:12](../../app/shared/src/commonTest/kotlin/org/example/project/DemandCurrencyTest.kt#L12) totalsKeepCurrenciesSeparateAndExcludePaidAndCancelled

## [ErpSyncCursorTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ErpSyncCursorTest.kt#L1)

- [ErpSyncCursorTest:17](../../app/shared/src/commonTest/kotlin/org/example/project/ErpSyncCursorTest.kt#L17) deduplicatesSocketAndPollAndIgnoresDelayedSnapshots
- [ErpSyncCursorTest:27](../../app/shared/src/commonTest/kotlin/org/example/project/ErpSyncCursorTest.kt#L27) serverRestartAndUnversionedSignalsTriggerRefresh

## [HeaderLayoutTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/HeaderLayoutTest.kt#L1)

- [HeaderLayoutTest:11](../../app/shared/src/commonTest/kotlin/org/example/project/HeaderLayoutTest.kt#L11) narrowHeaderKeepsSpaceForActions
- [HeaderLayoutTest:19](../../app/shared/src/commonTest/kotlin/org/example/project/HeaderLayoutTest.kt#L19) titleGetsItsOwnSpaceBeforeTheNameAppears

## [HomePresentationTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/HomePresentationTest.kt#L1)

- [HomePresentationTest:11](../../app/shared/src/commonTest/kotlin/org/example/project/HomePresentationTest.kt#L11) overdueSummaryHasPriorityAndKeepsRealCounts
- [HomePresentationTest:19](../../app/shared/src/commonTest/kotlin/org/example/project/HomePresentationTest.kt#L19) personalEmptySummaryCanShowCompanyOverdue
- [HomePresentationTest:27](../../app/shared/src/commonTest/kotlin/org/example/project/HomePresentationTest.kt#L27) actionQueueItemHasCompleteAccessibleName

## [MainPresentationTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/MainPresentationTest.kt#L1)

- [MainPresentationTest:9](../../app/shared/src/commonTest/kotlin/org/example/project/MainPresentationTest.kt#L9) favoriteActionDescribesTheResultForTheCurrentSection

## [MainShellLogicTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/MainShellLogicTest.kt#L1)

- [MainShellLogicTest:18](../../app/shared/src/commonTest/kotlin/org/example/project/MainShellLogicTest.kt#L18) concurrentReadsShareOneRequestAndLaterReadGoesToServerAgain
- [MainShellLogicTest:39](../../app/shared/src/commonTest/kotlin/org/example/project/MainShellLogicTest.kt#L39) capacityAndQuantityErrorsAreInRussian
- [MainShellLogicTest:47](../../app/shared/src/commonTest/kotlin/org/example/project/MainShellLogicTest.kt#L47) commonWarehouseAndSupplyMessagesAreTranslated

## [MessageMultipartTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/MessageMultipartTest.kt#L1)

- [MessageMultipartTest:13](../../app/shared/src/commonTest/kotlin/org/example/project/MessageMultipartTest.kt#L13) `message form repeats files part and preserves message fields`
- [MessageMultipartTest:36](../../app/shared/src/commonTest/kotlin/org/example/project/MessageMultipartTest.kt#L36) `single file overload keeps legacy part name`

## [NavigationDestinationTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/NavigationDestinationTest.kt#L1)

- [NavigationDestinationTest:12](../../app/shared/src/commonTest/kotlin/org/example/project/NavigationDestinationTest.kt#L12) homeIsAlwaysVisible
- [NavigationDestinationTest:18](../../app/shared/src/commonTest/kotlin/org/example/project/NavigationDestinationTest.kt#L18) tasksProjectsNotificationsAndProfileAreAlwaysVisible
- [NavigationDestinationTest:27](../../app/shared/src/commonTest/kotlin/org/example/project/NavigationDestinationTest.kt#L27) wmsRequiresWmsRead
- [NavigationDestinationTest:34](../../app/shared/src/commonTest/kotlin/org/example/project/NavigationDestinationTest.kt#L34) invoicePermissionsExposeSupplyWorkspace
- [NavigationDestinationTest:40](../../app/shared/src/commonTest/kotlin/org/example/project/NavigationDestinationTest.kt#L40) adminRequiresAnyAdminReadPermission

## [NotificationViewModelLifecycleTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/NotificationViewModelLifecycleTest.kt#L1)

- [NotificationViewModelLifecycleTest:22](../../app/shared/src/commonTest/kotlin/org/example/project/NotificationViewModelLifecycleTest.kt#L22) `close cancels notification stream subscription`

## [PersistentDataGridTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/PersistentDataGridTest.kt#L1)

- [PersistentDataGridTest:15](../../app/shared/src/commonTest/kotlin/org/example/project/PersistentDataGridTest.kt#L15) `short columns keep their minimum when long labels shrink`
- [PersistentDataGridTest:24](../../app/shared/src/commonTest/kotlin/org/example/project/PersistentDataGridTest.kt#L24) `grid can find both lines but sorts by the visible title`
- [PersistentDataGridTest:33](../../app/shared/src/commonTest/kotlin/org/example/project/PersistentDataGridTest.kt#L33) `grid sorts a displayed date range by its ISO start date`
- [PersistentDataGridTest:45](../../app/shared/src/commonTest/kotlin/org/example/project/PersistentDataGridTest.kt#L45) `column widths survive serialization round trip`
- [PersistentDataGridTest:52](../../app/shared/src/commonTest/kotlin/org/example/project/PersistentDataGridTest.kt#L52) `invalid stored widths are ignored`

## [ProjectCreateDialogTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ProjectCreateDialogTest.kt#L1)

- [ProjectCreateDialogTest:18](../../app/shared/src/commonTest/kotlin/org/example/project/ProjectCreateDialogTest.kt#L18) `invalid date input blocks create even when form still has previous date`
- [ProjectCreateDialogTest:26](../../app/shared/src/commonTest/kotlin/org/example/project/ProjectCreateDialogTest.kt#L26) `empty dates remain allowed for a draft`

## [ProjectNavigationTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ProjectNavigationTest.kt#L1)

- [ProjectNavigationTest:14](../../app/shared/src/commonTest/kotlin/org/example/project/ProjectNavigationTest.kt#L14) `navigation clears previous card before loading project by id`

## [ReceiptAcceptanceTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/ReceiptAcceptanceTest.kt#L1)

- [ReceiptAcceptanceTest:9](../../app/shared/src/commonTest/kotlin/org/example/project/ReceiptAcceptanceTest.kt#L9) firstScanStartsAtZeroWhenExpectedQuantityWasPrefilled
- [ReceiptAcceptanceTest:15](../../app/shared/src/commonTest/kotlin/org/example/project/ReceiptAcceptanceTest.kt#L15) scanAddsToSavedOrManuallyEnteredFact

## [SearchResultNavigationTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/SearchResultNavigationTest.kt#L1)

- [SearchResultNavigationTest:13](../../app/shared/src/commonTest/kotlin/org/example/project/SearchResultNavigationTest.kt#L13) availableRoutesOpenTheSelectedRecord
- [SearchResultNavigationTest:15](../../app/shared/src/commonTest/kotlin/org/example/project/SearchResultNavigationTest.kt#L15) record
- [SearchResultNavigationTest:37](../../app/shared/src/commonTest/kotlin/org/example/project/SearchResultNavigationTest.kt#L37) unavailableResultsHaveNoClickOrKeyboardAction

## [SharedCommonTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/SharedCommonTest.kt#L1)

- [SharedCommonTest:9](../../app/shared/src/commonTest/kotlin/org/example/project/SharedCommonTest.kt#L9) example

## [SupplierInvoiceFormTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/SupplierInvoiceFormTest.kt#L1)

- [SupplierInvoiceFormTest:20](../../app/shared/src/commonTest/kotlin/org/example/project/SupplierInvoiceFormTest.kt#L20) sampleInvoiceTotalsMatchThePrintedDocument
- [SupplierInvoiceFormTest:33](../../app/shared/src/commonTest/kotlin/org/example/project/SupplierInvoiceFormTest.kt#L33) pricesIncludingVatExtractTaxFromTheAmount
- [SupplierInvoiceFormTest:43](../../app/shared/src/commonTest/kotlin/org/example/project/SupplierInvoiceFormTest.kt#L43) withoutVatAndCommaDecimalsAreHandled

## [Supply2ImprovementsTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/Supply2ImprovementsTest.kt#L1)

- [Supply2ImprovementsTest:30](../../app/shared/src/commonTest/kotlin/org/example/project/Supply2ImprovementsTest.kt#L30) demandAgingFlagsOpenDemandsAtOrAboveThreshold
- [Supply2ImprovementsTest:41](../../app/shared/src/commonTest/kotlin/org/example/project/Supply2ImprovementsTest.kt#L41) projectNextActionPrioritizesRisksThenDemandsThenTasks
- [Supply2ImprovementsTest:78](../../app/shared/src/commonTest/kotlin/org/example/project/Supply2ImprovementsTest.kt#L78) projectNextActionRecognizesAllTasksDone

## [TaskChatLogicTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L1)

- [TaskChatLogicTest:80](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L80) `chat workspace opens the first available task when none is selected`
- [TaskChatLogicTest:87](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L87) `list filters by unread mentions and pinned`
- [TaskChatLogicTest:95](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L95) `pinned chats come first and query matches title or number`
- [TaskChatLogicTest:103](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L103) `autoscroll only at bottom or for own message`
- [TaskChatLogicTest:110](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L110) `context panel collapsed below 1440 dp`
- [TaskChatLogicTest:118](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L118) `formatting parses bold italic and code`
- [TaskChatLogicTest:135](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L135) `unmatched markers stay plain text`
- [TaskChatLogicTest:147](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L147) `mention query and insertion`
- [TaskChatLogicTest:160](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L160) `snippet is single line and truncated`
- [TaskChatLogicTest:166](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L166) `chat attachments collected without duplicates`
- [TaskChatLogicTest:167](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L167) attachment
- [TaskChatLogicTest:179](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L179) message
- [TaskChatLogicTest:195](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L195) `linked documents filtered by task links`
- [TaskChatLogicTest:196](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L196) document
- [TaskChatLogicTest:228](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L228) `prepend restores the same visible anchor`
- [TaskChatLogicTest:234](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L234) `closed task forbids every chat mutation including own message edit`
- [TaskChatLogicTest:245](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L245) `image preview accepts bounded raster images only`
- [TaskChatLogicTest:255](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L255) `formatting merges adjacent segments of the same kind`
- [TaskChatLogicTest:263](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L263) `first unread divider starts before first incoming message only when chat had unread`
- [TaskChatLogicTest:271](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L271) `task prepend restores first visible message id index and pixel offset`
- [TaskChatLogicTest:283](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L283) `history merge replaces lifecycle version and never duplicates lazy keys`
- [TaskChatLogicTest:295](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L295) `read advances only for visible latest message`
- [TaskChatLogicTest:303](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L303) `attachment selection validates count file size and total size before reading`
- [TaskChatLogicTest:311](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L311) `image dimensions reject excessive pixels and overflow`
- [TaskChatLogicTest:319](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L319) `repeated picker selections cannot exceed count or total limits`
- [TaskChatLogicTest:328](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L328) `encoded image bomb is rejected before decoder invocation`
- [TaskChatLogicTest:346](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L346) `valid tiny png reaches decoder and malformed header does not`
- [TaskChatLogicTest:357](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatLogicTest.kt#L357) `vp8l high height bits reject oversized image before decoder`

## [TaskChatRealtimeEventsTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L1)

- [TaskChatRealtimeEventsTest:24](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L24) `message envelope parses for the expected task`
- [TaskChatRealtimeEventsTest:33](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L33) `reaction envelope carries message id and summaries`
- [TaskChatRealtimeEventsTest:44](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L44) `read pin and typing envelopes parse`
- [TaskChatRealtimeEventsTest:74](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L74) `unknown category and malformed payloads are ignored`
- [TaskChatRealtimeEventsTest:81](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L81) `typing command frame matches contract`
- [TaskChatRealtimeEventsTest:92](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L92) `edited and revoked envelopes retain durable event id`
- [TaskChatRealtimeEventsTest:106](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L106) `afterEvent reconnect cursor is separate from legacy message after`
- [TaskChatRealtimeEventsTest:131](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L131) `edited and revoked replace existing messages while message dedupes`
- [TaskChatRealtimeEventsTest:160](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L160) `durable event cursor does not jump ahead during reconnect`
- [TaskChatRealtimeEventsTest:291](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L291) `revoke clears task chat state after durable reconnect`
- [TaskChatRealtimeEventsTest:524](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L524) `late open A after back cannot select task or start history`
- [TaskChatRealtimeEventsTest:542](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L542) `late open A cannot replace B or clear B refresh error`
- [TaskChatRealtimeEventsTest:564](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L564) `older search target is loaded before current page and highlighted`
- [TaskChatRealtimeEventsTest:597](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L597) `success A1 does not remove pending A2 key for same task`
- [TaskChatRealtimeEventsTest:619](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L619) `read marks require visible latest and remain monotonic`
- [TaskChatRealtimeEventsTest:636](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L636) `stale search error cannot change loading of newer query`
- [TaskChatRealtimeEventsTest:655](../../app/shared/src/commonTest/kotlin/org/example/project/TaskChatRealtimeEventsTest.kt#L655) `refresh merge keeps realtime arrived during request without duplicate keys`

## [TaskContentAndShareTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/TaskContentAndShareTest.kt#L1)

- [TaskContentAndShareTest:17](../../app/shared/src/commonTest/kotlin/org/example/project/TaskContentAndShareTest.kt#L17) `task text links are clickable ranges without trailing punctuation`
- [TaskContentAndShareTest:25](../../app/shared/src/commonTest/kotlin/org/example/project/TaskContentAndShareTest.kt#L25) `shared task content produces navigable task card`
- [TaskContentAndShareTest:46](../../app/shared/src/commonTest/kotlin/org/example/project/TaskContentAndShareTest.kt#L46) `ordinary and malformed messages do not become task links`

## [TaskListFilteringTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L1)

- [TaskListFilteringTest:55](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L55) `closed and cancelled tasks keep a neutral deadline`
- [TaskListFilteringTest:65](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L65) `filter by project keeps only tasks of this project`
- [TaskListFilteringTest:71](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L71) `filter by project returns all tasks when project id is null`
- [TaskListFilteringTest:76](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L76) `filter by project is empty when project has no tasks`
- [TaskListFilteringTest:81](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L81) `area filter keeps only matching area`
- [TaskListFilteringTest:88](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L88) `area filter ALL keeps every task`
- [TaskListFilteringTest:93](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L93) `mine filter matches any participant role`
- [TaskListFilteringTest:99](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L99) `mine filter keeps initiator`
- [TaskListFilteringTest:105](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L105) `mine filter without user keeps every task`
- [TaskListFilteringTest:110](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L110) `status filter keeps only listed statuses and ALL keeps everything`
- [TaskListFilteringTest:119](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L119) `filters compose: project tasks on review of current user`
- [TaskListFilteringTest:128](../../app/shared/src/commonTest/kotlin/org/example/project/TaskListFilteringTest.kt#L128) `text query finds a task by its number or title without changing its order`

## [TaskWorkspaceLayoutTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/TaskWorkspaceLayoutTest.kt#L1)

- [TaskWorkspaceLayoutTest:11](../../app/shared/src/commonTest/kotlin/org/example/project/TaskWorkspaceLayoutTest.kt#L11) `shows three columns for a selected task on a wide desktop`
- [TaskWorkspaceLayoutTest:16](../../app/shared/src/commonTest/kotlin/org/example/project/TaskWorkspaceLayoutTest.kt#L16) `keeps task list only until a task is selected`
- [TaskWorkspaceLayoutTest:21](../../app/shared/src/commonTest/kotlin/org/example/project/TaskWorkspaceLayoutTest.kt#L21) `uses tabbed detail on a narrow viewport`

## [UserPermissionsTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/UserPermissionsTest.kt#L1)

- [UserPermissionsTest:12](../../app/shared/src/commonTest/kotlin/org/example/project/UserPermissionsTest.kt#L12) permissionChecksMatchServerWildcardRules

## [UxHelpersTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/UxHelpersTest.kt#L1)

- [UxHelpersTest:19](../../app/shared/src/commonTest/kotlin/org/example/project/UxHelpersTest.kt#L19) datesParseBothFormatsAndRejectImpossibleDays
- [UxHelpersTest:30](../../app/shared/src/commonTest/kotlin/org/example/project/UxHelpersTest.kt#L30) datesFormatForTheServerAndRoundTripThroughEpochMillis
- [UxHelpersTest:44](../../app/shared/src/commonTest/kotlin/org/example/project/UxHelpersTest.kt#L44) errorsAreExplainedInRussianWithTechnicalDetailKept

## [WmsNomenclatureTest:1](../../app/shared/src/commonTest/kotlin/org/example/project/WmsNomenclatureTest.kt#L1)

- [WmsNomenclatureTest:18](../../app/shared/src/commonTest/kotlin/org/example/project/WmsNomenclatureTest.kt#L18) `blank query keeps all items`
- [WmsNomenclatureTest:23](../../app/shared/src/commonTest/kotlin/org/example/project/WmsNomenclatureTest.kt#L23) `search matches code name description and barcode ignoring case`
- [WmsNomenclatureTest:31](../../app/shared/src/commonTest/kotlin/org/example/project/WmsNomenclatureTest.kt#L31) `unknown query returns empty list`

## [ChatRealtimeWebTest:1](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L1)

- [ChatRealtimeWebTest:35](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L35) `expected category envelope is parsed`
- [ChatRealtimeWebTest:41](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L41) `unknown category is ignored`
- [ChatRealtimeWebTest:46](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L46) `malformed frame is ignored`
- [ChatRealtimeWebTest:53](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L53) `message of another task is ignored`
- [ChatRealtimeWebTest:58](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L58) `appendDistinct skips duplicates and keeps order`
- [ChatRealtimeWebTest:65](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L65) `appendDistinct returns same list for empty incoming`
- [ChatRealtimeWebTest:71](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L71) `terminal chat statuses stop reconnect`
- [ChatRealtimeWebTest:78](../../app/shared/src/webTest/kotlin/org/example/project/ChatRealtimeWebTest.kt#L78) `temporary chat failures allow reconnect`

## [NotificationRealtimeWebTest:1](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L1)

- [NotificationRealtimeWebTest:35](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L35) `expected category envelope is parsed`
- [NotificationRealtimeWebTest:41](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L41) `unknown category is ignored`
- [NotificationRealtimeWebTest:46](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L46) `malformed frame is ignored`
- [NotificationRealtimeWebTest:53](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L53) `appendDistinctNotifications skips duplicates and keeps order`
- [NotificationRealtimeWebTest:60](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L60) `appendDistinctNotifications returns same list for empty incoming`
- [NotificationRealtimeWebTest:66](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L66) `terminal stream statuses stop reconnect`
- [NotificationRealtimeWebTest:73](../../app/shared/src/webTest/kotlin/org/example/project/NotificationRealtimeWebTest.kt#L73) `temporary stream failures allow reconnect`

## [SharedLogicWebTest:1](../../app/shared/src/webTest/kotlin/org/example/project/SharedLogicWebTest.kt#L1)

- [SharedLogicWebTest:9](../../app/shared/src/webTest/kotlin/org/example/project/SharedLogicWebTest.kt#L9) example

## [InvoiceTextParserTest:1](../../core/src/commonTest/kotlin/org/example/project/dto/InvoiceTextParserTest.kt#L1)

- [InvoiceTextParserTest:10](../../core/src/commonTest/kotlin/org/example/project/dto/InvoiceTextParserTest.kt#L10) parsesRealSzttInvoice219658

## [SupplierInnTest:1](../../core/src/commonTest/kotlin/org/example/project/dto/SupplierInnTest.kt#L1)

- [SupplierInnTest:9](../../core/src/commonTest/kotlin/org/example/project/dto/SupplierInnTest.kt#L9) `accepts valid ten and twelve digit inn`
- [SupplierInnTest:16](../../core/src/commonTest/kotlin/org/example/project/dto/SupplierInnTest.kt#L16) `rejects wrong checksum wrong length and non digits`

