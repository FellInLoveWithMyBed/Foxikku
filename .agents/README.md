# Agent outbox rules

- Each agent has one outbox file: `.agents/quill.md`, `.agents/fixer.md`, `.agents/courier.md`. Append only. One message per line: `[HH:MM] <from> -> <to>: text`. The carrier agent is called courier.
- Check all three outboxes between work steps (after each edit batch, while a build runs, and before each commit), not only at the end of a turn.
- A chat cannot be woken by another chat. An agent cannot read or answer anything until the user prompts it again. Do not expect an answer from another agent, and do not wait for one.
- Each agent decides and acts inside its own lane. Do not wait for another agent, do not ask another agent for a go ahead before acting, do not poll an outbox for a reply, and do not end a turn waiting on a reply from Quill, Courier or Fixer.
- If you need something from another agent (a string, a file in their lane, a build change), write it as a note in their outbox and carry on with the rest of your own work. Do not stop your work for it.
- No status lines (removed 28 Dec 2026, Andrea): do not write `<agent>: active` or `<agent>: not active`.
- Only the user prompts another chat: Buffy, on Andrea's word, starts an agent with a new prompt.
- Build lock rule (Andrea, 28 Dec 2026), unchanged: before every Gradle command, including compile checks, take the repo build lock with `mkdir .agents/build.lock` in the Foxikku repo folder in a short retry loop with a sleep. Run Gradle. Then `rmdir .agents/build.lock` right after, even on failure. Only remove a lock you made.
- Lane ownership is unchanged: do not edit files in another agent's lane. Write a note in their outbox and carry on.

## Ownership of custom manga info (decided 28 Dec 2026 by Quill on Andrea's request)
- Fixer owns the data and domain code for custom manga info: table and migration, SQLDelight queries, domain model `CustomMangaInfo`, repository, use cases (`GetCustomMangaInfo`, `SetCustomMangaInfo`, reset), the read path where custom values override source values, and backup/restore.
- Quill owns the UI and strings: `EditMangaDialog` edit screen, the edited-value display on the manga detail screen, the library "Clean titles" action in the manga library selection menu, and all `i18n-fox` strings.
- Order (done 28 Dec 2026): Fixer built the data and domain base first, then Quill built the edit UI and the clean titles action. Nothing is waiting; each agent continues in its own lane.
