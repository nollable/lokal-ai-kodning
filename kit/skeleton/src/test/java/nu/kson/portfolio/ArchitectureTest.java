package nu.kson.portfolio;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Architecture rules for the hexagonal structure. Do not edit (agent rule).
 * allowEmptyShould(true) lets the rules pass before the packages exist.
 */
@AnalyzeClasses(packages = "nu.kson.portfolio", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsPlainJava = classes()
            .that().resideInAPackage("..portfolio.domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..portfolio.domain..", "java..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule applicationDependsOnlyOnDomain = classes()
            .that().resideInAPackage("..portfolio.application..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("..portfolio.application..", "..portfolio.domain..", "java..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule adaptersDoNotDependOnEachOther = slices()
            .matching("..portfolio.adapter.(*).(*)..")
            .should().notDependOnEachOther()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule adaptersDoNotDependOnConfig = classes()
            .that().resideInAPackage("..portfolio.adapter..")
            .should().onlyDependOnClassesThat().resideOutsideOfPackage("..portfolio.config..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllersOnlyInWebAdapter = classes()
            .that().areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .should().resideInAPackage("..portfolio.adapter.in.web..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule entitiesOnlyInPersistenceAdapter = classes()
            .that().areAnnotatedWith(jakarta.persistence.Entity.class)
            .should().resideInAPackage("..portfolio.adapter.out.persistence..")
            .allowEmptyShould(true);
}
