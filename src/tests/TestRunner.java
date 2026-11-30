package tests;

import storage.Status;
import storage.Storage;

public class TestRunner {
    private static int failures = 0;

    private static void check(String label, boolean condition) {
        if (condition) {
            System.out.println("PASS: " + label);
        } else {
            System.out.println("FAIL: " + label);
            failures++;
        }
    }

    private static boolean sameNames(String[] left, String[] right) {
        if (left.length != right.length) {
            return false;
        }
        for (int i = 0; i < left.length; i++) {
            if (!left[i].equals(right[i])) {
                return false;
            }
        }
        return true;
    }

    private static void failedCreate(Storage store, String label, String name,
            String content, Status expected) {
        int freeBefore = store.freeBlocks();
        String[] namesBefore = store.listFiles();
        String dumpBefore = store.dump();
        Status actual = store.create(name, content);
        check(label + " status", actual == expected);
        check(label + " leaves free blocks unchanged", store.freeBlocks() == freeBefore);
        check(label + " leaves directory unchanged", sameNames(store.listFiles(), namesBefore));
        check(label + " leaves all tables unchanged", store.dump().equals(dumpBefore));
        check(label + " invariants", store.checkInvariants());
    }

    private static String repeated(char character, int count) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < count; i++) {
            text.append(character);
        }
        return text.toString();
    }

    private static void testReadAndDelete() {
        Storage store = new Storage();
        check("initial free blocks", store.freeBlocks() == 32);
        check("initial invariants", store.checkInvariants());
        check("create eight characters", store.create("eight", "12345678") == Status.OK);
        check("read eight characters", "12345678".equals(store.read("eight")));
        check("eight characters use one block", store.freeBlocks() == 31);
        check("create nine characters", store.create("nine", "123456789") == Status.OK);
        check("read nine characters", "123456789".equals(store.read("nine")));
        check("nine characters use two blocks", store.freeBlocks() == 29);
        check("create empty content", store.create("empty", "") == Status.OK);
        check("read empty content", "".equals(store.read("empty")));
        check("empty content uses one block", store.freeBlocks() == 28);
        check("names in slot order", sameNames(store.listFiles(),
                new String[] { "eight", "nine", "empty" }));
        check("read missing file", store.read("missing") == null);
        check("read null name", store.read(null) == null);
        check("delete missing file", store.delete("missing") == Status.NOT_FOUND);
        check("delete null name", store.delete(null) == Status.NOT_FOUND);
        check("delete nine", store.delete("nine") == Status.OK);
        check("deleting nine returns two blocks", store.freeBlocks() == 30);
        check("deleted file cannot be read", store.read("nine") == null);
        check("delete eight", store.delete("eight") == Status.OK);
        check("delete empty", store.delete("empty") == Status.OK);
        check("all blocks returned", store.freeBlocks() == 32);
        check("directory empty", store.listFiles().length == 0);
        check("invariants after deletes", store.checkInvariants());
    }

    private static void testFailures() {
        Storage store = new Storage();
        failedCreate(store, "null name", null, "content", Status.BAD_NAME);
        failedCreate(store, "empty name", "", "content", Status.BAD_NAME);
        failedCreate(store, "blank name", " \t ", "content", Status.BAD_NAME);
        check("create existing name setup", store.create("same", "original") == Status.OK);
        failedCreate(store, "duplicate name", "same", "replacement", Status.NAME_EXISTS);
        check("original content preserved", "original".equals(store.read("same")));
        failedCreate(store, "too many blocks", "large",
                repeated('x', 32 * 8), Status.NO_SPACE);

        Storage fullDirectory = new Storage();
        for (int i = 0; i < 6; i++) {
            check("fill directory slot " + i,
                    fullDirectory.create("file" + i, "x") == Status.OK);
        }
        failedCreate(fullDirectory, "full directory", "seventh", "x",
                Status.NO_DIRECTORY_SLOT);
        failedCreate(fullDirectory, "duplicate takes precedence over full directory",
                "file0", "x", Status.NAME_EXISTS);
    }

    private static void testFirstFit() {
        Storage store = new Storage();
        check("first-fit create first file", store.create("first", "123456789") == Status.OK);
        check("first-fit create second file", store.create("second", "keep") == Status.OK);
        check("first-fit delete first file", store.delete("first") == Status.OK);
        String afterDelete = store.dump();
        check("deleted block zero cleared", afterDelete.contains("0\tempty\t-1\tfalse\n"));
        check("deleted block one cleared", afterDelete.contains("1\tempty\t-1\tfalse\n"));
        check("first-fit create replacement", store.create("replacement", "abcdefghi") == Status.OK);
        String afterCreate = store.dump();
        check("replacement reuses directory slot zero",
                afterCreate.contains("0\treplacement\t0\n"));
        check("replacement reuses block zero", afterCreate.contains("0\tabcdefgh\t1\ttrue\n"));
        check("replacement reuses block one", afterCreate.contains("1\ti\t-1\ttrue\n"));
        check("other file remains intact", "keep".equals(store.read("second")));
        check("first-fit invariants", store.checkInvariants());
    }

    private static void testDump() {
        Storage store = new Storage();
        check("dump test file created", store.create("a.txt", "Hello World") == Status.OK);
        String firstDump = store.dump();
        String secondDump = store.dump();
        check("dump contains file data", firstDump.contains("Hello Wo"));
        check("dump is unchanged when called twice", firstDump.equals(secondDump));
    }

    private static void testFullBank() {
        Storage store = new Storage();
        check("fill first half of bank",
                store.create("half", repeated('a', 16 * 8)) == Status.OK);
        check("fill second half of bank",
                store.create("other", repeated('b', 16 * 8)) == Status.OK);
        check("bank has no free blocks", store.freeBlocks() == 0);
        failedCreate(store, "full bank", "extra", "", Status.NO_SPACE);
        check("delete from full bank", store.delete("half") == Status.OK);
        check("sixteen blocks returned", store.freeBlocks() == 16);
        check("smaller create after delete", store.create("small", "hello") == Status.OK);
        check("smaller file reads back", "hello".equals(store.read("small")));
        check("other full-bank file unchanged", repeated('b', 16 * 8).equals(store.read("other")));
        check("full-bank invariants", store.checkInvariants());
    }

    private static void testMixedSequence() {
        Storage store = new Storage();
        for (int i = 0; i < 10; i++) {
            String name = "cycle" + i;
            check("sequence create " + i, store.create(name, "123456789") == Status.OK);
            check("sequence invariants after create " + i, store.checkInvariants());
            check("sequence delete " + i, store.delete(name) == Status.OK);
            check("sequence invariants after delete " + i, store.checkInvariants());
        }
    }

    public static void main(String[] args) {
        testReadAndDelete();
        testFailures();
        testFirstFit();
        testDump();
        testFullBank();
        testMixedSequence();
        if (failures != 0) {
            System.out.println("Failures: " + failures);
            System.exit(1);
        }
        System.out.println("All checks passed.");
    }
}
