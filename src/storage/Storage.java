package storage;

/**
 * An in-memory block-based file store. Names are case-sensitive and are kept
 * exactly as supplied. Content must not be null.
 */
public class Storage {
    public static final int BLOCK_SIZE = 8;
    public static final int NUM_BLOCKS = 32;
    public static final int NUM_FILES = 6;

    private final String[] data = new String[NUM_BLOCKS];
    private final int[] next = new int[NUM_BLOCKS];
    private final boolean[] used = new boolean[NUM_BLOCKS];
    private final String[] names = new String[NUM_FILES];
    private final int[] first = new int[NUM_FILES];

    /** Creates an empty store. */
    public Storage() {
        for (int b = 0; b < NUM_BLOCKS; b++) {
            data[b] = "";
            next[b] = -1;
        }
        for (int i = 0; i < NUM_FILES; i++) {
            first[i] = -1;
        }
    }

    /**
     * Creates a file using the lowest-numbered free blocks.
     *
     * @param name file name, not null, empty, or blank
     * @param content file content, not null; an empty string uses one block
     * @return BAD_NAME for a null, empty, or blank name; NAME_EXISTS for an
     *         existing name; NO_DIRECTORY_SLOT if the directory is full;
     *         NO_SPACE if too few blocks are free; otherwise OK. A failed
     *         create leaves the store unchanged.
     * @throws IllegalArgumentException if content is null and the name and
     *         directory checks succeeded
     */
    public Status create(String name, String content) {
        if (name == null || name.trim().isEmpty()) {
            return Status.BAD_NAME;
        }
        if (findFile(name) != -1) {
            return Status.NAME_EXISTS;
        }
        int slot = -1;
        for (int i = 0; i < NUM_FILES; i++) {
            if (names[i] == null) {
                slot = i;
                break;
            }
        }
        if (slot == -1) {
            return Status.NO_DIRECTORY_SLOT;
        }
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }

        int blocksNeeded = 1;
        if (!content.isEmpty()) {
            blocksNeeded = 1 + (content.length() - 1) / BLOCK_SIZE;
        }
        if (blocksNeeded > freeBlocks()) {
            return Status.NO_SPACE;
        }

        int previous = -1;
        int offset = 0;
        for (int b = 0; b < NUM_BLOCKS && blocksNeeded > 0; b++) {
            if (!used[b]) {
                int end = offset + Math.min(BLOCK_SIZE, content.length() - offset);
                data[b] = content.substring(offset, end);
                used[b] = true;
                next[b] = -1;
                if (previous == -1) {
                    first[slot] = b;
                } else {
                    next[previous] = b;
                }
                previous = b;
                offset = end;
                blocksNeeded--;
            }
        }
        names[slot] = name;
        return Status.OK;
    }

    /**
     * Reads a file in chain order.
     *
     * @param name name to look up, including null or a blank name
     * @return the complete content, or null if no file has that name
     */
    public String read(String name) {
        int slot = findFile(name);
        if (slot == -1) {
            return null;
        }
        StringBuilder content = new StringBuilder();
        int b = first[slot];
        while (b != -1) {
            content.append(data[b]);
            b = next[b];
        }
        return content.toString();
    }

    /**
     * Deletes a file and clears every block in its chain.
     *
     * @param name name to look up, including null or a blank name
     * @return NOT_FOUND if no file has that name; otherwise OK
     */
    public Status delete(String name) {
        int slot = findFile(name);
        if (slot == -1) {
            return Status.NOT_FOUND;
        }
        int b = first[slot];
        while (b != -1) {
            int following = next[b];
            used[b] = false;
            data[b] = "";
            next[b] = -1;
            b = following;
        }
        names[slot] = null;
        first[slot] = -1;
        return Status.OK;
    }

    /** @return the number of blocks not in use */
    public int freeBlocks() {
        int count = 0;
        for (int b = 0; b < NUM_BLOCKS; b++) {
            if (!used[b]) {
                count++;
            }
        }
        return count;
    }

    /** @return existing names in directory slot order */
    public String[] listFiles() {
        int count = 0;
        for (int i = 0; i < NUM_FILES; i++) {
            if (names[i] != null) {
                count++;
            }
        }
        String[] result = new String[count];
        int index = 0;
        for (int i = 0; i < NUM_FILES; i++) {
            if (names[i] != null) {
                result[index] = names[i];
                index++;
            }
        }
        return result;
    }

    /**
     * Checks the directory and all block chains, including the free-block and
     * empty-directory-slot representations.
     *
     * @return true only when the store's invariants hold
     */
    public boolean checkInvariants() {
        // COUNT: compare freeBlocks() with a separate count of free blocks.
        int free = 0;
        for (int b = 0; b < NUM_BLOCKS; b++) {
            if (!used[b]) {
                free++;
                if (!"".equals(data[b]) || next[b] != -1) {
                    return false;
                }
            }
        }
        if (freeBlocks() != free) {
            return false;
        }

        // NAMES: directory entries must not have duplicate names.
        for (int i = 0; i < NUM_FILES; i++) {
            if (names[i] != null) {
                for (int j = i + 1; j < NUM_FILES; j++) {
                    if (names[i].equals(names[j])) {
                        return false;
                    }
                }
            } else if (first[i] != -1) {
                return false;
            }
        }

        boolean[] owned = new boolean[NUM_BLOCKS];
        for (int i = 0; i < NUM_FILES; i++) {
            if (names[i] == null) {
                continue;
            }
            int b = first[i];
            // LIVE: a file starts at a used block and ends at -1.
            if (b < 0 || b >= NUM_BLOCKS) {
                return false;
            }
            while (b != -1) {
                if (b < 0 || b >= NUM_BLOCKS || !used[b]) {
                    return false;
                }
                // ALONE: no block is visited twice, even within one chain.
                if (owned[b]) {
                    return false;
                }
                owned[b] = true;
                b = next[b];
            }
        }
        // OWNED: every used block belongs to a directory entry's chain.
        for (int b = 0; b < NUM_BLOCKS; b++) {
            if (used[b] && !owned[b]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Displays the directory table, block table, and free-block count.
     * Backslashes, tabs, and line breaks in names and data are escaped.
     *
     * @return a readable snapshot of the store
     */
    public String dump() {
        StringBuilder result = new StringBuilder();
        result.append("Directory\nSlot\tName\tFirst\n");
        for (int i = 0; i < NUM_FILES; i++) {
            result.append(i).append('\t');
            result.append(names[i] == null ? "empty" : display(names[i]));
            result.append('\t').append(first[i]).append('\n');
        }
        result.append("Blocks\nBlock\tData\tNext\tUsed\n");
        for (int b = 0; b < NUM_BLOCKS; b++) {
            result.append(b).append('\t');
            result.append(data[b].isEmpty() ? "empty" : display(data[b])).append('\t');
            result.append(next[b]).append('\t').append(used[b]).append('\n');
        }
        result.append("freeBlocks(): ").append(freeBlocks()).append('\n');
        return result.toString();
    }

    private int findFile(String name) {
        for (int i = 0; i < NUM_FILES; i++) {
            if (names[i] != null && names[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }

    private String display(String value) {
        return value.replace("\\", "\\\\").replace("\t", "\\t")
                .replace("\r", "\\r").replace("\n", "\\n");
    }
}
