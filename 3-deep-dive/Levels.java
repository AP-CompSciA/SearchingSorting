/**
 * YOUR FILE. Fill in one method per dive, save, then click "Dive".
 * Keep the method names and parameters exactly as they are.
 * Every method must call itself. No loops, except in Dive 7.
 */
public class Levels {

    /** Dive 1: return 1 + 2 + ... + n. If n is 0, return 0. n is never negative. */
    public static int sumTo(int n) {
        if(n == 0) return 0;
        return n + sumTo(n-1);
    }

    /** Dive 2: return the sum of the digits of n. For 472, return 13. n is never negative. */
    public static int sumDigits(int n) {
        if(n < 10) return n;
        return (n % 10) + sumDigits(n / 10);
    }

    /** Dive 3: return s with its characters in reverse order. */
    public static String reverse(String s) {
        if(s.length() == 0) return s;
        return reverse(s.substring(1)) + s.substring(0, 1);
    }

    /** Dive 4: return the total of the values from index to the end of the array. */
    public static int sumFrom(int[] readings, int index) {
        if(index >= readings.length) return 0;
        if(index == readings.length - 1) return readings[readings.length-1];
        return readings[index] + sumFrom(readings, index + 1);
    }

    /** Dive 5: return true if s reads the same forward and backward. */
    public static boolean isPalindrome(String s) {
        if(s.length()<=1) return true;
        if(!s.substring(0, 1).equals(s.substring(s.length()-1))) return false;
        return isPalindrome(s.substring(1, s.length()-1));
    }

    /**
     * Dive 6: depths is sorted from smallest to largest. Return the index of target,
     * looking only from index low to index high. Return -1 if it is not there.
     */
    public static int binarySearch(int[] depths, int target, int low, int high) {
        int guess = (low + high) / 2;
        if(low > high) return -1;
        if(depths[guess] == target) return guess;
        if(target < depths[guess]) high = guess - 1;
        else low = guess + 1;
        return binarySearch(depths, target, low, high);
    }

    /**
     * Dive 7: low to mid is sorted, and mid + 1 to high is sorted. Combine them so
     * that low to high is sorted. Do not change anything else. Loops are allowed here.
     */
    public static void merge(int[] data, int low, int mid, int high) {
        int[] merged = new int[high - low + 1];
        int lowIndex = low;
        int highIndex = mid + 1;
        for(int i=0; i<merged.length; i++) {
            if(lowIndex > mid) {
                merged[i] = data[highIndex];
                highIndex++;
            } else if(highIndex > high) {
                merged[i] = data[lowIndex];
                lowIndex++;
            } else if(data[lowIndex] < data[highIndex]) {
                merged[i] = data[lowIndex];
                lowIndex++;
            } else {
                merged[i] = data[highIndex];
                highIndex++;
            }
        }
        for(int i=0; i<merged.length; i++) {
            data[low + i] = merged[i];
        }
    }

    /** Dive 8: sort data from index low to index high using merge sort. */
    public static void mergeSort(int[] data, int low, int high) {
        if(high - low < 1) return;
        int middle = (low + high) / 2;
        mergeSort(data, low, middle);
        mergeSort(data, middle + 1, high);
        merge(data, low, middle, high);
    }
}
