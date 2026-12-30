package kienzle.garbage;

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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the garbage cans of a municipality from the configuration directory of the user.
 * <p>
 * Releases before 1.2.0 read and wrote {@code garbageCans.xml} in the working directory of the
 * launcher, therefore an existing file in that directory is copied to the new location once.
 * A broken configuration is never overwritten, the application continues with the default bins so
 * that a single typing error in the XML does not stop the calendar.
 */
public final class GarbageCanConfig {

    /**
     * @param garbageCans the bins to show in the calendar, never empty
     * @param activeFile  the file the bins were read from, may be the legacy file
     * @param writable    whether the user configuration can be written during this run
     * @param warnings    human readable problems that the user should see, empty on a normal start
     */
    public record LoadResult(List<GarbageCan> garbageCans, Path activeFile, boolean writable,
                             List<String> warnings) {
    }

    private GarbageCanConfig() {
    }

    public static LoadResult loadOrCreate(Path targetFile, Path legacyFile) {
        List<String> warnings = new ArrayList<>();
        Path activeFile = targetFile;

        if (!Files.isRegularFile(targetFile) && legacyFile != null && Files.isRegularFile(legacyFile)) {
            activeFile = migrate(legacyFile, targetFile, warnings);
        }

        List<GarbageCan> garbageCans = null;
        if (Files.isRegularFile(activeFile)) {
            try {
                garbageCans = GarbageCan.loadFromXML(activeFile);
                if (garbageCans.isEmpty()) {
                    warnings.add("The configuration " + activeFile.toAbsolutePath()
                            + " has no garbage can, the default bins are used.");
                    garbageCans = null;
                }
            } catch (Exception e) {
                warnings.add("The configuration " + activeFile.toAbsolutePath()
                        + " could not be read, the default bins are used: " + e.getMessage());
                garbageCans = null;
            }
        }

        if (garbageCans == null) {
            garbageCans = GarbageCan.defaultGarbageCans();
            if (!Files.isRegularFile(targetFile)) {
                try {
                    createParentDirectory(targetFile);
                    GarbageCan.saveToXML(garbageCans, targetFile);
                } catch (Exception e) {
                    warnings.add("The default configuration could not be written to "
                            + targetFile.toAbsolutePath() + ": " + e.getMessage());
                }
            }
        }

        boolean writable = isWritable(targetFile);
        if (!writable) {
            warnings.add("The configuration " + targetFile.toAbsolutePath()
                    + " cannot be written, changes of the garbage cans have no effect.");
        }

        return new LoadResult(garbageCans, activeFile, writable, warnings);
    }

    /**
     * Copies an old configuration into the user directory and keeps it there. When the copy fails,
     * for example because the user directory is not writable, the old file stays in use.
     */
    private static Path migrate(Path legacyFile, Path targetFile, List<String> warnings) {
        try {
            createParentDirectory(targetFile);
            Files.copy(legacyFile, targetFile);
            warnings.add("The configuration " + legacyFile.toAbsolutePath() + " was copied to "
                    + targetFile.toAbsolutePath() + ".");
            return targetFile;
        } catch (Exception e) {
            warnings.add("The configuration " + legacyFile.toAbsolutePath() + " could not be copied to "
                    + targetFile.toAbsolutePath() + ", it is read from the old place: " + e.getMessage());
            return legacyFile;
        }
    }

    private static void createParentDirectory(Path file) throws Exception {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    /**
     * A configuration can only be replaced when a new file may be created next to it, the permission
     * bits of the existing file itself are not enough.
     */
    private static boolean isWritable(Path file) {
        try {
            createParentDirectory(file);
        } catch (Exception e) {
            return false;
        }
        Path parent = file.toAbsolutePath().getParent();
        return parent != null && Files.isWritable(parent);
    }
}
