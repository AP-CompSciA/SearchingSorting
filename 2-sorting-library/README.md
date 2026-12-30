# Sorting Library: sorting algorithms for AP CS A

Follows CSAwesome 4.15. The night shift has to get the shelves in order before the library opens.

## Start the lesson
Open `Runner.java` in this folder and click **Run**. If VS Code asks whether you trust the authors, check that this is your class repository, then choose **Yes, I trust the authors**.

The lesson page should open in your browser. If it doesn't, allow pop-ups for the site, or go to http://localhost:8080 (in Codespaces, open port 8080 from the **Ports** tab).

**Alternative:** from the repository root, in a Git Bash, Mac, Linux or Codespaces terminal:

    bash run.sh sorting-library

Stop one lesson (**Ctrl+C** or the **Stop** button) before starting another.

## Play
Edit `Levels.java`, save, and click **Check the shelf**. Every task is open.

| Task | Method | Skill |
|---|---|---|
| 1 | `swap` | Swapping two elements |
| 2 | `indexOfSmallest` | Finding the index of a minimum |
| 3 | `selectionStep` | One step of selection sort |
| 4 | `selectionSort` | Selection sort |
| 5 | `insertStep` | One step of insertion sort |
| 6 | `insertionSort` | Insertion sort |
| 7 | `countShifts` | Informal run-time comparison |
| 8 | `sortByPages` | Sorting objects (uses `Book.java`) |

## Teacher notes
- **What the tests cannot see:** Tasks 4, 6 and 8 check the finished order, so any correct sort you write yourself passes. Read the code to confirm the algorithm. In Task 8, a selection sort fails only when its swaps disturb books with equal pages.
- **Library sorts:** a `.sort(...)` or `.sorted(...)` call anywhere in `Levels.java` stops every task until it is removed. This is a simple text check, not a guarantee.
- **Helpers:** students may call earlier methods (such as `swap` in Task 3). A bug in the earlier method will then fail the later task too.
- **Discussion for Task 7:** compare the shift counts for the "already sorted" and "backwards" shelves. Then ask why selection sort does the same number of comparisons for both.
