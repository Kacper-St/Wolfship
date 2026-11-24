package pl.wolfship;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;

public final class DoNotIncludeTestJars implements ImportOption {

    private static final String TEST_JAR_SUFFIX = "-tests.jar";

    @Override
    public boolean includes(Location location) {
        return !location.contains(TEST_JAR_SUFFIX);
    }
}
