package pl.wolfship;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.springframework.beans.factory.annotation.Autowired;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

@AnalyzeClasses(packages = "pl.wolfship",
        importOptions = {ImportOption.DoNotIncludeTests.class, DoNotIncludeTestJars.class})
class ArchitectureTest {

    @ArchTest
    private static final ArchRule apiDoesNotUseRepositories = noClasses()
            .that().resideInAPackage("..api..")
            .should().dependOnClassesThat().resideInAPackage("..domain.repository..");

    @ArchTest
    private static final ArchRule noImplClassesExceptGeneratedMappers = noClasses()
            .that().haveSimpleNameNotEndingWith("MapperImpl")
            .should().haveSimpleNameEndingWith("Impl");

    @ArchTest
    private static final ArchRule noFieldInjection = noFields()
            .should().beAnnotatedWith(Autowired.class);

    @ArchTest
    private static final ArchRule entitiesResideInDomainModel = classes()
            .that().areAnnotatedWith(Entity.class)
            .should().resideInAPackage("..domain.model..");

    @ArchTest
    private static final ArchRule valueObjectsStayOutOfContracts = noClasses()
            .that().resideInAnyPackage("..api.dto..", "pl.wolfship.events..")
            .should().dependOnClassesThat().resideInAPackage("..domain.model.valueobject..");

    @ArchTest
    private static final ArchRule domainDoesNotDependOnOuterLayers = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..api..", "..application..");
}
