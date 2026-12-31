package io.github.tegidgoodmanjones.cadarn.progression;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Keeps the progression engine free of Spring, persistence and HTTP. */
@AnalyzeClasses(
        packages = "io.github.tegidgoodmanjones.cadarn.progression",
        importOptions = ImportOption.DoNotIncludeTests.class)
public class ProgressionArchitectureTest {
    @ArchTest
    static final ArchRule progressionIsIndependant = classes()
            .that()
            .resideInAPackage("..progression..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "..progression..");
}
