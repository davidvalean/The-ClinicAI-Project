package com.clinic.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class EmergencyDetectionServiceTest {

    private final EmergencyDetectionService service = new EmergencyDetectionService();

    @ParameterizedTest
    @ValueSource(strings = {
            "Am o durere în piept de o oră",
            "DURERE ÎN PIEPT",
            "Mă doare pieptul și transpir",
            "Nu pot să... nu pot respira bine",
            "nu pot respira",
            "Am dificultăți de respirație",
            "Tatăl meu a leșinat acum 5 minute",
            "am lesinat azi dimineata",
            "si-a pierdut cunoștința",
            "Cred că bunica face un AVC, are fața strâmbată",
            "I have chest pain",
            "I can't breathe",
            "I can’t breathe",
            "He passed out",
            // words in between the key terms
            "Am o durere puternică în piept",
            "Simt o apăsare mare în piept",
            "I have a sharp pain in my chest",
            "Nu mai pot să respir",
            "Respir foarte greu de azi"
    })
    void detectsEmergencies(String message) {
        assertThat(service.isEmergency(message)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Am o erupție pe piele care mă mănâncă",
            "Mă doare genunchiul când urc scările",
            "Am febră 38 de două zile",
            "Vreau o programare la dermatologie",
            "Am dureri de cap dimineața",
            "Unde găsesc un cardiolog?",
            "Am dureri de spate și de genunchi",
            "Vreau un control al pieptului la cardiologie"
    })
    void ignoresNonEmergencies(String message) {
        assertThat(service.isEmergency(message)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void emptyMessageIsNotAnEmergency(String message) {
        assertThat(service.isEmergency(message)).isFalse();
        assertThat(service.findEmergencySigns(message)).isEmpty();
    }

    @Test
    void returnsTheMatchedPhrases() {
        assertThat(service.findEmergencySigns("Am durere în piept și nu pot respira"))
                .containsExactly("durere in piept", "nu pot respira");
    }

    @Test
    void shortKeywordDoesNotMatchInsideAnotherWord() {
        // "avc" must not be found inside an unrelated word.
        assertThat(service.isEmergency("Am fost la Havcom ieri")).isFalse();
    }

    @Test
    void normalizeRemovesDiacriticsCaseAndExtraSpaces() {
        assertThat(EmergencyDetectionService.normalize("  Mă   DOARE  ţeasta, șoldul  "))
                .isEqualTo("ma doare teasta, soldul");
    }
}
