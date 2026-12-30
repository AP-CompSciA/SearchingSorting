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
        int temp = shelf[i];
        shelf[i] = shelf[j];
        shelf[j] = temp;
    }

    /**
     * Task 2: return the index of the smallest value from index start to the end.
     * If the smallest value appears more than once there, return its first index.
     */
    public static int indexOfSmallest(int[] shelf, int start) {
        int smallest = shelf[start];
        int smallestIndex = start;
        for(int i=start; i<shelf.length; i++) {
            if(shelf[i] < smallest) {
                smallest = shelf[i];
                smallestIndex = i;
            }
        }
        return smallestIndex;
    }

    /**
     * Task 3: one step of selection sort. Swap the value at index i with the
     * smallest value from index i to the end (the first one, if there is a tie).
     */
    public static void selectionStep(int[] shelf, int i) {
        int smallestIndex = indexOfSmallest(shelf, i);
        swap(shelf, i, smallestIndex);
    }

    /** Task 4: sort the whole shelf using selection sort. */
    public static void selectionSort(int[] shelf) {
        for(int i=0; i<shelf.length; i++) {
            selectionStep(shelf, i);
        }
    }

    /**
     * Task 5: one step of insertion sort. Indexes 0 to i - 1 are already sorted.
     * Move the value at index i left to where it belongs, shifting larger values right.
     * Do not change anything after index i.
     */
    public static void insertStep(int[] shelf, int i) {
        while(i > 0 && shelf[i] < shelf[i-1]) {
            int temp = shelf[i-1];
            shelf[i-1] = shelf[i];
            shelf[i] = temp;
            i--;
        }
    }

    /** Task 6: sort the whole shelf using insertion sort. */
    public static void insertionSort(int[] shelf) {
        for(int i=0; i<shelf.length; i++) insertStep(shelf, i);
    }

    /**
     * Task 7: sort the shelf using insertion sort and return the number of shifts.
     * A shift is one value moving one place to the right.
     */
    public static int countShifts(int[] shelf) {
        int totalShifts = 0;
        for(int i=0; i<shelf.length; i++) {
            int index = i;
            while(index > 0 && shelf[index] < shelf[index-1]) {
                totalShifts++;
                int temp = shelf[index-1];
                shelf[index-1] = shelf[index];
                shelf[index] = temp;
                index--;
            }
        }
        return totalShifts;
    }

    /**
     * Task 8: sort the books from fewest pages to most, using insertion sort.
     * Books with the same number of pages stay in their original order.
     */
    public static void sortByPages(ArrayList<Book> books) {
        for(int i=0; i<books.size(); i++) {
            int index = i;
            while(index > 0 && books.get(index).getPages() < books.get(index-1).getPages()) {
                Book temp = books.get(index-1);
                books.set(index-1, books.get(index));
                books.set(index, temp);
                index--;
            }
        }
    }
}
