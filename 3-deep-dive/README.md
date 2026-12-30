# Deep Dive: recursion for AP CS A

Follows CSAwesome 4.16 and 4.17. Each level is a dive that goes further down.

## Start the lesson
Open `Runner.java` in this folder and click **Run**. If VS Code asks whether you trust the authors, check that this is your class repository, then choose **Yes, I trust the authors**.

The lesson page should open in your browser. If it doesn't, allow pop-ups for the site, or go to http://localhost:8080 (in Codespaces, open port 8080 from the **Ports** tab).

**Alternative:** from the repository root, in a Git Bash, Mac, Linux or Codespaces terminal:

    bash run.sh deep-dive

Stop one lesson (**Ctrl+C** or the **Stop** button) before starting another.

## Play
Edit `Levels.java`, save, and click **Dive**. Every dive is open.

| Dive | Method | Skill |
|---|---|---|
| 1 | `sumTo` | Base case and recursive call |
| 2 | `sumDigits` | Shrinking a number |
| 3 | `reverse` | Recursion on Strings |
| 4 | `sumFrom` | Recursion on arrays |
| 5 | `isPalindrome` | Two base cases |
| 6 | `binarySearch` | Recursive binary search |
| 7 | `merge` | Merging two sorted halves |
| 8 | `mergeSort` | Merge sort |

## Teacher notes
- **Exam scope:** CSAwesome notes that writing recursive code is not on the AP exam. This lesson has students write it as practice, so pair it with tracing questions.
- **Recursion check:** Dives 1 to 6 require the method to call itself and use no loops. A helper with a different name does not count.
- **Limits of the check:** it reads the source text, so it cannot show that the recursive call matters. Read the code too.
- **Dive 6:** one test uses 5,000,000 values, so a search that checks one value per call overflows.
- **Dive 8:** it uses the student's `merge`, so finish Dive 7 first.
