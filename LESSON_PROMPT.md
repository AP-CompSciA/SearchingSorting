# Prompt: generate a new lesson

Fill in the blanks, then paste everything below the line into an AI coding assistant that can read and edit this repository.

---

Create a new lesson in this repository.

- **Topic:** [e.g. ArrayList traversal]
- **Course reference:** [e.g. CSAwesome section number]
- **Folder:** [number-lesson-name, e.g. 4-case-files]
- **Theme:** [e.g. detective cases, or "you choose"]
- **Number of levels:** [1 to 9]
- **Students already know:** [skills they can use]
- **Students have not learned:** [things the solutions must not require]

## Follow the existing lessons

Read the existing lesson folders first and match their structure, behavior and tone. The new folder needs:

- `Runner.java`: serves `web/` on port 8080 (or `PORT`), recompiles `Levels.java` on each check, runs tests in a separate process with a 5-second limit, and prints `<Lesson Name> running at http://localhost:<port>`
- `Levels.java`: one method per level, each with a short comment and a `// TODO`. Use a single top-level class with static methods
- `web/index.html`, `web/app.js`, `web/style.css`
- `README.md` with start instructions, a level/skill table and teacher notes
- `.project` (copy one and set `<name>` to the lesson name) and `.classpath` (copy unchanged)
- any supporting Java classes, listed in the `Runner.java` compile step

## Lesson design

- Teach one new idea per level, from easiest to hardest.
- Give each level a short story, the exact method signature and a hint that does not give away the answer.
- Test with hand-picked edge cases and random values, so hard-coded answers fail.
- Write error messages that tell a student what was expected and what they got.
- Check for unwanted changes to arrays or objects passed in.
- Keep every level open, and save progress in the browser under a key unique to this lesson.
- Keep level numbering consistent across `Runner.java`, `app.js`, `Levels.java` and the README.

## Update the rest of the repository

- Add a configuration to `.vscode/launch.json`, matching the others.
- Add the lesson to the lists in `run.sh` and the root `README.md`.

## Check your work

1. Fill in correct solutions temporarily and confirm every level passes when run repeatedly.
2. Try common mistakes and confirm the tests catch them.
3. Restore the starter `Levels.java` and confirm no level passes and it compiles.

Do not commit solutions to `main`. Give them to me separately so I can add them to the `answers` branch.

Show me the level plan before writing any files.