package ro.upb.resq;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Reguli de arhitectură stratificată verificate automat cu ArchUnit (IMPLEMENTARE.md — Etapa 0):
 * controllerele nu accesează direct repository-urile și nu expun entități JPA;
 * serviciile și repository-urile nu depind de stratul HTTP.
 */
@AnalyzeClasses(packages = "ro.upb.resq", importOptions = ImportOption.DoNotIncludeTests.class)
class ArhitecturaTest {

    @ArchTest
    static final ArchRule controllereleNuDepindDeRepository = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..")
            .because("Accesul la baza de date trebuie să treacă exclusiv prin stratul service.");

    @ArchTest
    static final ArchRule controllereleNuExpunEntitatiJpa = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..model.entity..")
            .because("Stratul HTTP comunică doar prin DTO-uri, niciodată prin entități JPA.");

    @ArchTest
    static final ArchRule serviciileNuDepindDeControllere = noClasses()
            .that().resideInAPackage("..service..")
            .should().dependOnClassesThat().resideInAPackage("..controller..")
            .because("Logica de business nu trebuie să depindă de stratul de prezentare HTTP.");

    @ArchTest
    static final ArchRule repositoryurileNuDepindDeServiciiSauControllere = noClasses()
            .that().resideInAPackage("..repository..")
            .should().dependOnClassesThat().resideInAnyPackage("..service..", "..controller..")
            .because("Stratul de persistență nu trebuie să depindă de straturile superioare.");
}
