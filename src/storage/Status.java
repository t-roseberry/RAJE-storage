package storage;

/** The result of creating or deleting a file. */
public enum Status {
    OK,
    NAME_EXISTS,
    NO_SPACE,
    NO_DIRECTORY_SLOT,
    NOT_FOUND,
    BAD_NAME
}
