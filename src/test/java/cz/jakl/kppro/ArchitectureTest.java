package cz.jakl.kppro;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/**
 * Hlídá směr závislostí mezi vrstvami (README 3.1, M1): web → service → persistence.
 * Balíček domain je sdílený (I8) a sám nesmí záviset na žádné vrstvě.
 */
@AnalyzeClasses(packages = "cz.jakl.kppro", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule layers = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Web").definedBy("cz.jakl.kppro.web..")
            .layer("Service").definedBy("cz.jakl.kppro.service..")
            .layer("Persistence").definedBy("cz.jakl.kppro.persistence..")
            .whereLayer("Web").mayNotBeAccessedByAnyLayer()
            .whereLayer("Service").mayOnlyBeAccessedByLayers("Web")
            .whereLayer("Persistence").mayOnlyBeAccessedByLayers("Service");

    @ArchTest
    static final ArchRule domainIsIndependent = noClasses()
            .that().resideInAPackage("cz.jakl.kppro.domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("cz.jakl.kppro.web..", "cz.jakl.kppro.service..", "cz.jakl.kppro.persistence..");

    /** Žádné SQL / přístup k DB v obsluze endpointu. */
    @ArchTest
    static final ArchRule webHasNoDatabaseAccess = noClasses()
            .that().resideInAPackage("cz.jakl.kppro.web..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("org.springframework.jdbc..", "org.springframework.data..",
                    "org.springframework.transaction..", "java.sql..")
            .orShould().dependOnClassesThat().haveFullyQualifiedName("jakarta.persistence.EntityManager");

    /** Aplikační vrstva nezná HTTP. */
    @ArchTest
    static final ArchRule serviceDoesNotKnowHttp = noClasses()
            .that().resideInAPackage("cz.jakl.kppro.service..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("org.springframework.web..", "org.springframework.http..",
                    "jakarta.servlet..", "org.springframework.ui..");
}
