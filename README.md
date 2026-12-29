 <!--REPLACE ME-->
# AP CS A: _\_\_\_\_\_\_ Unit_
 
## Running a lesson

**In GitHub Codespaces:** create a codespace, open a lesson's `Runner.java`, and click **Run**.

**On your own computer:** install JDK 21 and the VS Code **Extension Pack for Java**. Open the repository folder itself, then click **Run** on a lesson's `Runner.java`.

**Trust:** if VS Code asks whether you trust the authors of the files, check that this is your class repository, then choose **Yes, I trust the authors**. Java features and Run are limited until you do.

The lesson page should open in your browser. If it doesn't, allow pop-ups for the site, or go to http://localhost:8080 (in Codespaces, open port 8080 from the **Ports** tab).

You can also start a lesson from a Git Bash, Mac, Linux or Codespaces terminal:
     <!--REPLACE ME-->

    bash run.sh treasure-grid

 <!--REPLACE ME-->
Lessons: `a`, `b`, `c`.
 
Edit the `Levels.java` in the same folder as the lesson you are running. Stop one lesson (**Ctrl+C** or the **Stop** button) before starting another, then refresh the browser tab.
 
## Checking the answers
 
Select the branch name on the bottom toolbar and choose `answers`. If Git blocks the switch because you have edited files, choose **Stash & Checkout**. After switching back to `main`, run **Git: Pop Latest Stash** from the Command Palette to restore your work.
 
## If Run stays on "Importing projects"
 
1. Make sure you opened this folder, not one that contains it.
2. Open the Command Palette and run **Java: Clean Java Language Server Workspace**.
3. If the folder is in OneDrive, iCloud or Dropbox, clone it somewhere that is not synced.

<!-- DELETE FROM HERE DOWN -->

## Teachers: making a new unit
 
Create a repository from this template, then make these changes.
 
### 1. Replace the lesson folders

See (and delete before publishing)
 
Name each folder with a number, a hyphen and the lesson name, such as `1-lesson-name`. `run.sh` relies on this pattern. Each folder needs:
 
- `Runner.java`, which starts the lesson server on port 8080
- `Levels.java`, which students edit
- `web/`, the lesson page
- `.project` and `.classpath`
- any other Java files the lesson uses
 
### 2. Update the project files
 
- **`.project`:** set `<name>` to the lesson name. Each project needs a different name. The filter `<id>` can stay as it is.
- **`.classpath`:** copy it unchanged.
 
`.project` and `.classpath` are hidden in the VS Code file list. To see them, remove their lines from `files.exclude` in `.vscode/settings.json`, or edit them on GitHub.
 
### 3. Update the other files
 
- **`.vscode/launch.json`:** for each lesson, change `name`, `projectName` (must match `<name>` in `.project`) and the folder in `cwd`.
- **`.devcontainer/devcontainer.json`:** change the unit name.
- **`run.sh`:** change the lesson list in its message.
- **`README.md`:** change the title and lesson list.
 
### 4. Make the answers branch
 
Get `main` working first. Then create a branch named `answers` from it, add the solutions to each `Levels.java`, and push it. Do this before students create their codespaces.
 
### 5. Test
 
Create a new codespace and run every lesson. Check that Source Control shows no changes and that `answers` appears in the branch list.
