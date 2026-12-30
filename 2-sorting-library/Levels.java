import java.util.ArrayList;

/**
 * YOUR FILE. Fill in one method per task, save, then click "Check the shelf".
 * Keep the method names and parameters exactly as they are.
 * Write the sorting yourself (no Arrays.sort, Collections.sort or .sort).
 * Every shelf is sorted from smallest to largest.
 */
public class Levels {

    /** Task 1: trade the values at indexes i and j. */
    public static void swap(int[] shelf, int i, int j) {
        // TODO
    }

    /**
     * Task 2: return the index of the smallest value from index start to the end.
     * If the smallest value appears more than once there, return its first index.
     */
    public static int indexOfSmallest(int[] shelf, int start) {
        // TODO
        return -1;
    }

    /**
     * Task 3: one step of selection sort. Swap the value at index i with the
     * smallest value from index i to the end (the first one, if there is a tie).
     */
    public static void selectionStep(int[] shelf, int i) {
        // TODO
    }

    /** Task 4: sort the whole shelf using selection sort. */
    public static void selectionSort(int[] shelf) {
        // TODO
    }

    /**
     * Task 5: one step of insertion sort. Indexes 0 to i - 1 are already sorted.
     * Move the value at index i left to where it belongs, shifting larger values right.
     * Do not change anything after index i.
     */
    public static void insertStep(int[] shelf, int i) {
        // TODO
    }

    /** Task 6: sort the whole shelf using insertion sort. */
    public static void insertionSort(int[] shelf) {
        // TODO
    }

    /**
     * Task 7: sort the shelf using insertion sort and return the number of shifts.
     * A shift is one value moving one place to the right.
     */
    public static int countShifts(int[] shelf) {
        // TODO
        return -1;
    }

    /**
     * Task 8: sort the books from fewest pages to most, using insertion sort.
     * Books with the same number of pages stay in their original order.
     */
    public static void sortByPages(ArrayList<Book> books) {
        // TODO
    }
}
