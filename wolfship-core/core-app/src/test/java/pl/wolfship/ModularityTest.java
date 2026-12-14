package pl.wolfship;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;
import pl.wolfship.config.DataInitializer;

@DisplayName("Application modules")
class ModularityTest {

    private static final DoNotIncludeTestJars TEST_JARS = new DoNotIncludeTestJars();

    private static final DescribedPredicate<JavaClass> IGNORED = DescribedPredicate.describe(
            "test jar classes and the dev-only seed that reaches into other modules",
            javaClass -> javaClass.isEquivalentTo(DataInitializer.class) || isInTestJar(javaClass));

    @Test
    @DisplayName("respect module boundaries and are documented")
    void respectModuleBoundariesAndAreDocumented() {
        ApplicationModules modules = ApplicationModules.of(BackendApplication.class, IGNORED);

        modules.verify();

        new Documenter(modules).writeDocumentation();
    }

    private static boolean isInTestJar(JavaClass javaClass) {
        return javaClass.getSource()
                .map(source -> !TEST_JARS.includes(Location.of(source.getUri())))
                .orElse(false);
    }
}
