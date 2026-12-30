package kienzle.config;

/*
 * Copyright 2024 Siegfried Kienzle
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Keeps a second instance of the application from writing the data of the user at the same time.
 *
 * <p>Every change is stored immediately, so two windows would overwrite each other silently. The lock
 * is owned by the operating system and disappears together with the process, therefore a lock of a
 * crashed instance never has to be removed by hand.</p>
 *
 * <p>The lock file itself is deliberately kept in the configuration directory. Deleting it would open
 * a window in which a third instance locks a new file while a running instance still holds the
 * removed one.</p>
 */
public final class ApplicationLock implements AutoCloseable {

    /**
     * Name of the file that carries the lock of the running instance.
     */
    public static final String LOCK_FILE_NAME = "application.lock";

    public enum Status {
        /** This instance owns the lock and may write the data of the user. */
        LOCKED,
        /** Another instance owns the lock. */
        ALREADY_RUNNING,
        /** The lock could not be created, the directory of the user is probably not writable. */
        NOT_LOCKABLE
    }

    /**
     * Outcome of {@link #tryAcquire(Path)}. The lock is only present when the status is
     * {@link Status#LOCKED}.
     */
    public record Result(Status status, ApplicationLock lock, Path lockFile) {

        public boolean isLocked() {
            return status == Status.LOCKED;
        }
    }

    private final FileChannel channel;
    private final FileLock lock;

    private boolean closed;

    private ApplicationLock(FileChannel channel, FileLock lock) {
        this.channel = channel;
        this.lock = lock;
    }

    /**
     * Tries to lock the given directory for this instance of the application. The directory is created
     * when it does not exist yet, because the lock is the first file written there.
     *
     * @param directory configuration directory of the current user
     * @return the outcome, never {@code null}
     */
    public static Result tryAcquire(Path directory) {
        Path lockFile = directory.resolve(LOCK_FILE_NAME);
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            return new Result(Status.NOT_LOCKABLE, null, lockFile);
        }

        FileChannel channel = null;
        try {
            channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            FileLock fileLock = channel.tryLock();
            if (fileLock == null) {
                closeQuietly(channel);
                return new Result(Status.ALREADY_RUNNING, null, lockFile);
            }
            return new Result(Status.LOCKED, new ApplicationLock(channel, fileLock), lockFile);
        } catch (OverlappingFileLockException e) {
            // the same virtual machine already holds the lock, which happens in the tests
            closeQuietly(channel);
            return new Result(Status.ALREADY_RUNNING, null, lockFile);
        } catch (IOException e) {
            closeQuietly(channel);
            return new Result(Status.NOT_LOCKABLE, null, lockFile);
        }
    }

    /**
     * Gives the lock back, which is what closing the window of the application does. Calling the
     * method more than once is allowed.
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            lock.release();
        } catch (IOException e) {
            // the channel below is closed in any case, which releases the lock as well
        }
        closeQuietly(channel);
    }

    private static void closeQuietly(FileChannel channel) {
        if (channel == null) {
            return;
        }
        try {
            channel.close();
        } catch (IOException e) {
            // nothing can be done about a lock file that cannot be closed
        }
    }
}
