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

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every change is written immediately, therefore a second instance of the application would destroy
 * the entries of the first one. The lock of the operating system is the only reliable way to notice
 * that another window is already open.
 *
 * <p>Every lock of a test is closed again, an open file would keep the temporary directory of the test
 * from being removed on Windows.</p>
 */
class ApplicationLockTest {

    @TempDir
    Path directory;

    @Test
    void theFirstInstanceGetsTheLock() {
        try (ApplicationLock lock = acquireLocked(directory)) {
            assertNotNull(lock);
            assertTrue(Files.isRegularFile(directory.resolve(ApplicationLock.LOCK_FILE_NAME)));
        }
    }

    @Test
    void aSecondInstanceIsRefused() {
        try (ApplicationLock first = acquireLocked(directory)) {
            ApplicationLock.Result second = ApplicationLock.tryAcquire(directory);

            assertEquals(ApplicationLock.Status.ALREADY_RUNNING, second.status());
            assertFalse(second.isLocked());
            assertNull(second.lock());
            assertEquals(directory.resolve(ApplicationLock.LOCK_FILE_NAME), second.lockFile());
        }
    }

    @Test
    void theLockIsFreeAfterTheApplicationIsClosed() {
        ApplicationLock first = acquireLocked(directory);
        first.close();

        try (ApplicationLock again = acquireLocked(directory)) {
            assertNotNull(again);
        }
    }

    @Test
    void closingTheSameLockTwiceKeepsItReusable() {
        ApplicationLock lock = acquireLocked(directory);
        lock.close();
        lock.close();

        try (ApplicationLock again = acquireLocked(directory)) {
            assertNotNull(again);
        }
    }

    @Test
    void theConfigurationDirectoryIsCreatedForTheLock() throws IOException {
        Path missing = directory.resolve("new").resolve("calendar");
        assertFalse(Files.exists(missing));

        try (ApplicationLock lock = acquireLocked(missing)) {
            assertTrue(Files.isDirectory(missing));
            assertTrue(Files.isRegularFile(missing.resolve(ApplicationLock.LOCK_FILE_NAME)));
        }
    }

    @Test
    void twoDirectoriesAreLockedIndependently() {
        Path firstDirectory = directory.resolve("first");
        Path secondDirectory = directory.resolve("second");

        try (ApplicationLock first = acquireLocked(firstDirectory);
             ApplicationLock second = acquireLocked(secondDirectory)) {
            assertNotNull(first);
            assertNotNull(second);
        }
    }

    @Test
    void theLockFileStaysWhereItIs() {
        ApplicationLock lock = acquireLocked(directory);
        Path lockFile = directory.resolve(ApplicationLock.LOCK_FILE_NAME);
        lock.close();

        // removing the file would let a third instance lock a new file while a running instance still
        // holds the old one, so the file is kept on purpose
        assertTrue(Files.isRegularFile(lockFile));

        try (ApplicationLock again = acquireLocked(directory)) {
            assertNotNull(again);
        }
    }

    @Test
    void anUnwritableDirectoryCannotBeLocked() throws IOException {
        Path unwritable = directory.resolve("protected");
        Files.createDirectories(unwritable);
        unwritable.toFile().setWritable(false);
        Assumptions.assumeTrue(isReallyReadOnly(unwritable),
                "the operating system does not let this test make a directory read only");
        try {
            ApplicationLock.Result result = ApplicationLock.tryAcquire(unwritable);

            assertEquals(ApplicationLock.Status.NOT_LOCKABLE, result.status());
            assertFalse(result.isLocked());
            assertNull(result.lock());
        } finally {
            unwritable.toFile().setWritable(true);
        }
    }

    /**
     * A directory that is not writable does not mean the same thing on every operating system, so the
     * assumption of the test above is checked by writing a file into the directory.
     */
    private static boolean isReallyReadOnly(Path directory) {
        Path probe = directory.resolve("probe");
        try {
            Files.createFile(probe);
        } catch (IOException e) {
            return true;
        }
        try {
            Files.delete(probe);
        } catch (IOException e) {
            // the probe of the assumption is not needed by the test itself
        }
        return false;
    }

    /**
     * Helper that fails with a useful message when a directory cannot be locked, so that the tests read
     * like the situation they describe.
     */
    private static ApplicationLock acquireLocked(Path directory) {
        ApplicationLock.Result result = ApplicationLock.tryAcquire(directory);
        assertEquals(ApplicationLock.Status.LOCKED, result.status(), "the directory must be lockable");
        return result.lock();
    }
}
