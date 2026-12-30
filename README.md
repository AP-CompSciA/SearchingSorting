# AP CS A: Searching and Sorting Unit
 
## Running a lesson

**In GitHub Codespaces:** create a codespace, open a lesson's `Runner.java`, and click **Run**.

**On your own computer:** install JDK 21 and the VS Code **Extension Pack for Java**. Open the repository folder itself, then click **Run** on a lesson's `Runner.java`.

**Trust:** if VS Code asks whether you trust the authors of the files, check that this is your class repository, then choose **Yes, I trust the authors**. Java features and Run are limited until you do.

The lesson page should open in your browser. If it doesn't, allow pop-ups for the site, or go to http://localhost:8080 (in Codespaces, open port 8080 from the **Ports** tab).

You can also start a lesson from a Git Bash, Mac, Linux or Codespaces terminal:

    bash run.sh treasure-grid

Lessons: `case-files`, `sorting-library`, `c`.
 
Edit the `Levels.java` in the same folder as the lesson you are running. Stop one lesson (**Ctrl+C** or the **Stop** button) before starting another, then refresh the browser tab.
 
## Checking the answers
 
Select the branch name on the bottom toolbar and choose `answers`. If Git blocks the switch because you have edited files, choose **Stash & Checkout**. After switching back to `main`, run **Git: Pop Latest Stash** from the Command Palette to restore your work.
 
## If Run stays on "Importing projects"
 
1. Make sure you opened this folder, not one that contains it.
2. Open the Command Palette and run **Java: Clean Java Language Server Workspace**.
3. If the folder is in OneDrive, iCloud or Dropbox, clone it somewhere that is not synced.
