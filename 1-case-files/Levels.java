import java.util.ArrayList;

/**
 * YOUR FILE. Fill in one method per case, save, then click "Investigate".
 * Keep the method names and parameters exactly as they are.
 * Write the search yourself (no indexOf, contains or Arrays.binarySearch).
 */
public class Levels {

    /** Case 1: return the first index of badge, or -1 if it is not there. */
    public static int findBadge(int[] badges, int badge) {
        for(int i=0; i<badges.length; i++){
            if(badges[i]==badge) return i;
        }
        return -1;
    }

    /** Case 2: return the first index of name, or -1 if it is not there. */
    public static int findSuspect(String[] names, String name) {
        for(int i=0; i<names.length; i++) {
            if(names[i].equals(name)) return i;
        }
        return -1;
    }

    /** Case 3: search from the front. Return how many clues you checked before you could stop. */
    public static int cluesChecked(ArrayList<String> clues, String target) {
        for(int i=0; i<clues.size(); i++) {
            if(clues.get(i).equals(target)) return i+1;
        }
        return clues.size();
    }

    /**
     * Case 4: return {row, col} of the first match, searching row by row.
     * Return {-1, -1} if the key is not there.
     */
    public static int[] findKey(int[][] lockers, int key) {
        for(int row=0; row<lockers.length; row++) {
            for(int col=0; col<lockers[row].length; col++) {
                if(lockers[row][col] == key) return new int[]{row, col};
            }
        }
        return new int[]{-1, -1};
    }

    /** Case 5: return true if the word appears anywhere on the board. */
    public static boolean onTheBoard(String[][] board, String word) {
        for(String[] row : board) {
            for(String boardWord : row) {
                if(boardWord.equals(word)) return true;
            }
        }
        return false;
    }

    /** Case 6: binary search. files is sorted. Return the index of id, or -1. */
    public static int findFile(int[] files, int id) {
        int i = files.length / 2;
        int start = 0;
        int end = files.length-1;
        if(files.length == 0) return -1;
        while(start <= end) {
            int currentId = files[i];
            if(currentId == id) return i;
            if(id < currentId) {
                end = i - 1;
            } else {
                start = i + 1;
            }
            i = (start + end) / 2;
        }
        return -1;
    }

    /** Case 7: binary search. names is in alphabetical order. Return the index of name, or -1. */
    public static int findAlias(String[] names, String name) {
        int i = names.length / 2;
        int start = 0;
        int end = names.length - 1;
        if(names.length == 0) return -1;
        while(start <= end) {
            String currentName = names[i];
            if(currentName.equals(name)) return i;
            if(name.compareTo(currentName) < 0) {
                end = i - 1;
            } else start = i + 1;
            i = (start + end) / 2;
        }
        return -1;
    }

    /**
     * Case 8: binary search, using mid = (low + high) / 2.
     * Return how many words you checked, whether or not the word is there.
     */
    public static int wordsChecked(ArrayList<String> words, String target) {
        int numberChecked = 0;
        int low = 0;
        int high = words.size() - 1;
        int mid = (low + high) / 2;
        while(low <= high) {
            numberChecked++;
            if(words.get(mid).equals(target)) return numberChecked;
            if(target.compareTo(words.get(mid)) < 0) {
                high = mid - 1;
            } else low = mid + 1;
            mid = (low + high) / 2;
        }
        return numberChecked;
    }
}
