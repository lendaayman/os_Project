package util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class InputValidatorTest {

  @Test
  void scenarioE_validationErrors() {
    List<InputValidator.ProcessDraft> drafts = List.of(
        new InputValidator.ProcessDraft("P1", "0", "-1"),   // burst invalid
        new InputValidator.ProcessDraft("", "0", "2"),       // id invalid
        new InputValidator.ProcessDraft("P1", "1", "3")      // duplicate id
    );

    InputValidator.ValidationResult result = InputValidator.validateForSimulation(drafts, "2");
    assertFalse(result.isValid());

    String allErrors = String.join("\n", result.getErrors());
    assertTrue(allErrors.contains("Burst Time must be > 0."));
    assertTrue(allErrors.contains("Process ID is required and cannot be empty."));
    assertTrue(allErrors.contains("Duplicate Process ID: 'P1'"));
  }
}

