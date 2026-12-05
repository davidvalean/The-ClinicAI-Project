package com.clinic.backend.service;

import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

// Looks for emergency symptoms in the patient's message with a fixed keyword list.
// It works independently of the AI model: if the model misses an emergency, the backend still
// marks the answer as urgent, so the frontend shows the "call 112" banner.
//
// AiService calls it before the model: a message with emergency signs gets the 112 answer directly.
@Service
public class EmergencyDetectionService {

    // Phrases are written without diacritics and in lower case, because the message is normalized
    // the same way before matching ("Durere în piept" -> "durere in piept").
    // Romanian first (the interface language), then the common English equivalents.
    private static final List<String> EMERGENCY_PHRASES = List.of(
            // chest pain
            "durere in piept", "dureri in piept", "durere toracica", "dureri toracice",
            "ma doare pieptul", "ma doare in piept", "apasare in piept", "presiune in piept",
            "chest pain",
            // breathing difficulties
            "nu pot respira", "nu mai pot respira", "respir greu", "respir cu greu",
            "dificultati de respiratie", "dificultate de respiratie", "dificultati respiratorii",
            "ma sufoc", "sufocare", "lipsa de aer", "nu am aer", "nu mai am aer",
            "can't breathe", "cannot breathe", "shortness of breath", "difficulty breathing",
            // loss of consciousness
            "pierderea cunostintei", "pierdere de cunostinta", "si-a pierdut cunostinta",
            "mi-am pierdut cunostinta", "am lesinat", "a lesinat", "lesin", "inconstient",
            "fainted", "unconscious", "passed out", "loss of consciousness",
            // stroke signs
            "accident vascular", "avc", "paralizat", "fata strambata", "nu pot vorbi",
            "stroke",
            // severe bleeding
            "sangerare abundenta", "sangereaza abundent", "hemoragie",
            "heavy bleeding", "severe bleeding",
            // self-harm
            "vreau sa ma sinucid", "sinucidere", "sa-mi iau viata", "sa ma omor",
            "suicide", "kill myself"
    );

    // A sign we look for: the name reported back (e.g. "durere in piept") and the pattern that finds it.
    private record Sign(String name, Pattern pattern) {
    }

    // "(?<![a-z])" means the match must start at the beginning of a word,
    // so "avc" does not match inside another word, while "lesin" still matches "lesinat".
    private static final String WORD_START = "(?<![a-z])";

    // Patients often put words in between: "durere puternica in piept", "pain in my chest".
    // These patterns allow one to three words there and report the same sign name as the fixed phrase.
    private static final List<Sign> FLEXIBLE_SIGNS = List.of(
            new Sign("durere in piept", Pattern.compile(
                    WORD_START + "(durere|dureri|apasare|presiune|junghi)(?: \\S+){1,3} (in|la) piept")),
            new Sign("chest pain", Pattern.compile(
                    WORD_START + "(pain|pressure|tightness)(?: \\S+){0,2} (in|on) (my |the |his |her )?chest")),
            new Sign("nu pot respira", Pattern.compile(
                    WORD_START + "nu (mai )?pot (sa )?respir")),
            new Sign("respir greu", Pattern.compile(
                    WORD_START + "respir(?: \\S+){1,2} greu"))
    );

    // The fixed phrases first (one pattern each), then the flexible ones.
    private static final List<Sign> SIGNS = Stream.concat(
            EMERGENCY_PHRASES.stream()
                    .map(phrase -> new Sign(phrase, Pattern.compile(WORD_START + Pattern.quote(phrase)))),
            FLEXIBLE_SIGNS.stream()
    ).toList();

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    public boolean isEmergency(String message) {
        return !findEmergencySigns(message).isEmpty();
    }

    // The phrases found in the message, e.g. ["durere in piept"]. Empty list if none.
    public List<String> findEmergencySigns(String message) {
        if (message == null || message.isBlank()) {
            return List.of();
        }
        String text = normalize(message);
        return SIGNS.stream()
                .filter(sign -> sign.pattern().matcher(text).find())
                .map(Sign::name)
                .distinct()
                .toList();
    }

    // Lower case, no diacritics (ă->a, î->i, ș/ş->s, ț/ţ->t), single spaces,
    // and the typographic apostrophe replaced with a normal one.
    static String normalize(String text) {
        String withoutDiacritics = DIACRITICS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        return WHITESPACE.matcher(withoutDiacritics.toLowerCase(Locale.ROOT).replace('’', '\''))
                .replaceAll(" ")
                .trim();
    }
}
