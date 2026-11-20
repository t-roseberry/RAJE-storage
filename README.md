# raje-storage

This is a small in-memory, block-based file storage layer for teaching.
It does not save files to disk. The placeholder app is where students can
later build an interface.

## Data model

There are 32 blocks and 6 directory slots. Each block holds up to 8 Java
`char` values (UTF-16 code units). A file occupies a chain of blocks; even an
empty file takes one block. The lowest-numbered available blocks are chosen
first.

The block arrays are `String[] data`, `int[] next`, and `boolean[] used`.
The directory arrays are `String[] names` and `int[] first`. A free block has
`used[b] == false`, `data[b].equals("")`, and `next[b] == -1`. An empty
directory slot has `names[i] == null` and `first[i] == -1`. A chain ends at
`next[b] == -1`.

Names are case-sensitive and stored exactly as supplied. Blank names are
rejected; names with nonblank characters and surrounding spaces are allowed.
Content must be non-null; empty content is allowed.

## API

Import `storage.Storage` and `storage.Status`. For example:

```java
Storage store = new Storage();
Status result = store.create("a.txt", "Hello World");
String content = store.read("a.txt");
Status deleted = store.delete("a.txt");
int available = store.freeBlocks();
String[] files = store.listFiles();
boolean valid = store.checkInvariants();
String tables = store.dump();
```

- `create(name, content)` returns a `Status` and leaves the entire store
  unchanged on any status failure. Checks are performed in the order shown
  below. If the name and directory checks pass, null content throws
  `IllegalArgumentException`; it is not treated as empty.
- `read(name)` returns the original content, or `null` if no file has that
  name. A null or blank name is simply not found.
- `delete(name)` frees and clears every block and its directory slot; it
  returns `OK`, or `NOT_FOUND` if no file has that name. A null or blank
  name is simply not found.
- `freeBlocks()` counts free blocks.
- `listFiles()` returns existing names in directory slot order.
- `checkInvariants()` checks the block count, ownership, disjoint chains,
  live chains, and distinct names, as well as cleared free blocks and empty
  slots.
- `dump()` returns the directory and block tables and free-block count.
  Tabs, line breaks, and backslashes in names and data are escaped.

### Status values

The following examples assume a fresh store unless stated otherwise:

| Status | Meaning | Example |
| --- | --- | --- |
| `OK` | The file was created or deleted. | `store.create("a", "hello")` |
| `BAD_NAME` | The create name is null, empty, or blank. | `store.create("  ", "hello")` |
| `NAME_EXISTS` | A file already has that exact name. | `store.create("a", "one"); store.create("a", "two")` |
| `NO_DIRECTORY_SLOT` | All six directory slots are occupied. | After creating six distinct files: `store.create("seventh", "x")` |
| `NO_SPACE` | There are too few free blocks for the content. | `store.create("large", text)` where `text` has 257 characters |
| `NOT_FOUND` | There is no file with that name to delete. | `store.delete("missing")` |

These expected failure cases do not throw exceptions. `read` returns `null`
for a missing file instead of a status.

## How a file becomes a block chain

Start with an empty store and call `create("a.txt", "Hello World")`:

1. The name is valid and unused, directory slot 0 is free, and there are
   enough free blocks. Eleven characters need two 8-character blocks.
2. First-fit chooses blocks 0 and 1. Set `data[0]` to `"Hello Wo"`,
   `used[0]` to `true`, and `next[0]` to `1`.
3. Set `data[1]` to `"rld"`, `used[1]` to `true`, and `next[1]` to `-1`.
4. Set `names[0]` to `"a.txt"` and `first[0]` to `0`. There are now 30
   free blocks.
5. `read("a.txt")` starts at `first[0]`, follows `next` from block 0 to
   block 1, and joins the pieces into `"Hello World"`. `dump()` displays
   these tables.

## Windows: build, test, and run

Install a Java 8 JDK and make sure its `bin` directory is on `PATH` so both
`javac` and `java` are available. In the VS Code terminal, from the project
root, run:

```bat
test.bat
```

This compiles all sources into `out` and runs the self-written test runner.
A failed check makes the script exit with a nonzero status. `build.bat`
compiles without running tests; `run.bat` compiles and runs the placeholder
app, which prints `Interface goes here`. No Maven, Gradle, JUnit, or external
libraries are required.

## Rules

The `storage` package is read-only for students. Students work on branches
in the `app` package, building an interface on top of the storage API.
