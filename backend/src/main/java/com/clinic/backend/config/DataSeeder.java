package com.clinic.backend.config;

import com.clinic.backend.entity.Appointment;
import com.clinic.backend.entity.AppointmentStatus;
import com.clinic.backend.entity.Doctor;
import com.clinic.backend.entity.Review;
import com.clinic.backend.entity.Role;
import com.clinic.backend.entity.Specialty;
import com.clinic.backend.entity.User;
import com.clinic.backend.repository.AppointmentRepository;
import com.clinic.backend.repository.DoctorRepository;
import com.clinic.backend.repository.ReviewRepository;
import com.clinic.backend.repository.SpecialtyRepository;
import com.clinic.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.clinic.backend.entity.AppointmentStatus.CANCELLED;
import static com.clinic.backend.entity.AppointmentStatus.COMPLETED;
import static com.clinic.backend.entity.AppointmentStatus.SCHEDULED;
import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;

// Test data for local development. Each group is checked separately,
// so a database that already has specialties still receives the doctors.
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String DOCTOR_PASSWORD = "Doctor123!";
    private static final String DEMO_PATIENT_PASSWORD = "Pacient123!";

    private static final List<DayOfWeek> ALL_WEEK = List.of(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY);
    private static final List<DayOfWeek> MON_WED_FRI = List.of(MONDAY, WEDNESDAY, FRIDAY);
    private static final List<DayOfWeek> TUE_THU = List.of(TUESDAY, THURSDAY);

    private final SpecialtyRepository specialtyRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final ReviewRepository reviewRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void run(String... args) {
        seedSpecialties();
        seedUser("Admin", "Clinic", "admin@clinic.ro", "Admin123!", Role.ADMIN);
        seedUser("Pacient", "Test", "pacient@clinic.ro", "Pacient123!", Role.PATIENT);
        seedDoctors();
        seedAppointments();
        seedReviews();
    }

    private void seedSpecialties() {
        if (specialtyRepository.count() > 0) {
            return;
        }
        specialtyRepository.saveAll(List.of(
                new Specialty(null, "Cardiology", "Diagnosis and treatment of heart and blood vessel disorders."),
                new Specialty(null, "Dermatology", "Conditions of the skin, hair and nails."),
                new Specialty(null, "Neurology", "Disorders of the central and peripheral nervous system."),
                new Specialty(null, "Pediatrics", "Medical care for infants, children and adolescents."),
                new Specialty(null, "Orthopedics", "Conditions of the bones, joints and muscles."),
                new Specialty(null, "Ophthalmology", "Diagnosis and treatment of eye diseases."),
                new Specialty(null, "Internal Medicine", "Diagnosis and treatment of internal organ diseases in adults."),
                new Specialty(null, "Otolaryngology (ENT)", "Conditions of the ear, nose and throat.")
        ));
    }

    private void seedUser(String firstName, String lastName, String email, String password, Role role) {
        if (userRepository.findByEmail(email).isEmpty()) {
            userRepository.save(buildUser(firstName, lastName, email, password, role));
        }
    }

    private void seedDoctors() {
        if (doctorRepository.count() > 0) {
            return;
        }
        Map<String, Specialty> specialties = specialtyRepository.findAll().stream()
                .collect(Collectors.toMap(Specialty::getName, Function.identity()));

        doctorRepository.saveAll(List.of(
                doctor("Andrei", "Popescu", specialties.get("Cardiology"), "Interventional cardiologist.", ALL_WEEK, 9, 17),
                doctor("Elena", "Ionescu", specialties.get("Cardiology"), "Specialist in heart failure.", MON_WED_FRI, 8, 14),
                doctor("Maria", "Dumitrescu", specialties.get("Dermatology"), "Medical and aesthetic dermatology.", ALL_WEEK, 10, 18),
                doctor("Radu", "Stan", specialties.get("Neurology"), "Focused on migraines and epilepsy.", TUE_THU, 9, 15),
                doctor("Ioana", "Marin", specialties.get("Neurology"), "Stroke recovery and rehabilitation.", MON_WED_FRI, 12, 18),
                doctor("Mihai", "Georgescu", specialties.get("Pediatrics"), "General pediatrics.", ALL_WEEK, 8, 16),
                doctor("Ana", "Stoica", specialties.get("Pediatrics"), "Pediatric allergies and asthma.", TUE_THU, 10, 16),
                doctor("Vlad", "Constantin", specialties.get("Orthopedics"), "Sports injuries.", MON_WED_FRI, 9, 17),
                doctor("Cristina", "Munteanu", specialties.get("Ophthalmology"), "Cataract and refractive surgery.", ALL_WEEK, 9, 15),
                doctor("Bogdan", "Florea", specialties.get("Internal Medicine"), "Chronic disease management.", ALL_WEEK, 8, 14),
                doctor("Laura", "Nistor", specialties.get("Internal Medicine"), "Preventive medicine.", TUE_THU, 12, 18),
                doctor("Paul", "Rusu", specialties.get("Otolaryngology (ENT)"), "Sinus and hearing disorders.", MON_WED_FRI, 10, 16)
        ));
    }

    // Past and future appointments of the test patient, with different statuses, spread over
    // several months so the admin statistics have something to show. Dates are relative to today
    // and moved off weekends.
    // It uses the doctors that already exist in the database (first ones by id) instead of fixed
    // emails, because an older database may contain doctors created by an earlier version of this seeder.
    // Every entry has a different time of day, so even if the same doctor is reused for several
    // entries, two of them can never fall in the same slot.
    private void seedAppointments() {
        if (appointmentRepository.count() > 0) {
            return;
        }
        List<Doctor> doctors = doctorRepository.findAll(Sort.by("id"));
        User patient = userRepository.findByEmail("pacient@clinic.ro").orElse(null);
        if (doctors.isEmpty() || patient == null) {
            return;
        }

        // The first doctor (lowest id) gets the most entries; it is the one to log in with for the demo.
        appointmentRepository.saveAll(List.of(
                appointment(patient, doctors, 0, -14, "09:00", COMPLETED, "Annual check-up"),
                appointment(patient, doctors, 0, -3, "09:30", SCHEDULED, "Chest pain follow-up"),
                appointment(patient, doctors, 0, 2, "10:00", SCHEDULED, "ECG results"),
                appointment(patient, doctors, 0, 5, "10:30", CANCELLED, "Blood pressure check"),
                appointment(patient, doctors, 1, -30, "11:00", COMPLETED, "Skin rash"),
                appointment(patient, doctors, 1, 3, "11:30", SCHEDULED, "Mole check"),
                appointment(patient, doctors, 2, -60, "12:00", COMPLETED, "Vaccination"),
                appointment(patient, doctors, 2, -10, "12:30", CANCELLED, "Fever"),
                appointment(patient, doctors, 3, 7, "13:00", SCHEDULED, "Eye exam"),
                appointment(patient, doctors, 4, -45, "13:30", COMPLETED, "Diabetes control"),
                appointment(patient, doctors, 4, -2, "14:00", SCHEDULED, "Blood test review")
        ));
    }

    // Reviews for the demo, each on a COMPLETED appointment of an extra demo patient.
    // The test patient (pacient@clinic.ro) gets no reviews, so their completed appointments
    // still show the "Leave a review" button.
    // Each doctor is checked separately: a doctor who already has reviews is skipped, so new demo
    // reviews also reach an older database without duplicating the ones already there.
    //
    // First group (the integration tests rely on these exact numbers):
    //   doctor 1: 3 reviews (4.3), doctor 2: 4 reviews (4.8), doctor 3: 2 reviews (no average yet).
    // Dates are 4-13 days ago, so they come after the test patient's oldest appointment with the
    // first doctor, and every entry has a different time of day, so two of them never share a slot.
    //
    // Second group (doctors 4-11, see moreDemoReviews): most doctors get an average, so the ranking is
    // visible in every specialty; doctor 6 gets 12 reviews (more than one page of the public list),
    // doctor 9 only 1 (not enough for an average) and doctor 12 none.
    private void seedReviews() {
        List<Doctor> doctors = doctorRepository.findAll(Sort.by("id"));
        if (doctors.isEmpty()) {
            return;
        }
        User ana = demoPatient("Ana", "Pavel");
        User mihai = demoPatient("Mihai", "Radu");
        User ioana = demoPatient("Ioana", "Vasile");
        User george = demoPatient("George", "Enache");
        List<User> patients = List.of(ana, mihai, ioana, george,
                demoPatient("Elena", "Dobre"), demoPatient("Cristian", "Lungu"),
                demoPatient("Andreea", "Matei"), demoPatient("Florin", "Toma"));

        List<DemoReview> entries = new ArrayList<>(List.of(
                new DemoReview(ana, 0, -12, "14:30", 5, "Very thorough consultation, explained everything clearly."),
                new DemoReview(mihai, 0, -9, "15:00", 4, "Good doctor, but I waited about 20 minutes."),
                new DemoReview(ioana, 0, -6, "15:30", 4, null),
                new DemoReview(ana, 1, -13, "08:00", 5, "Kind, patient and very professional."),
                new DemoReview(mihai, 1, -11, "08:30", 5, "She took the time to answer all my questions."),
                new DemoReview(ioana, 1, -8, "12:00", 4, "Helpful advice about my treatment."),
                new DemoReview(george, 1, -5, "12:30", 5, null),
                new DemoReview(ana, 2, -7, "16:00", 5, "Quick diagnosis and the treatment worked."),
                new DemoReview(george, 2, -4, "16:30", 3, "Correct, but the consultation felt rushed.")
        ));
        entries.addAll(moreDemoReviews(patients));

        List<Appointment> appointments = new ArrayList<>();
        List<Review> reviews = new ArrayList<>();
        Map<Integer, Boolean> skipDoctor = new HashMap<>();
        for (DemoReview entry : entries) {
            // A doctor index that does not exist in this database, or a doctor who already has reviews.
            boolean skip = skipDoctor.computeIfAbsent(entry.doctorIndex(), index ->
                    index >= doctors.size() || reviewRepository.existsByDoctorId(doctors.get(index).getId()));
            if (skip) {
                continue;
            }
            Appointment appointment = appointment(entry.patient(), doctors, entry.doctorIndex(),
                    entry.daysFromToday(), entry.time(), COMPLETED, "Consultation");
            appointments.add(appointment);

            Review review = new Review();
            review.setAppointment(appointment);
            review.setPatient(appointment.getPatient());
            review.setDoctor(appointment.getDoctor());
            review.setRating(entry.rating());
            review.setComment(entry.comment());
            review.setCreatedAt(appointment.getEndTime().plusHours(3));
            reviews.add(review);
        }
        appointmentRepository.saveAll(appointments);
        reviewRepository.saveAll(reviews);
    }

    // Doctors 4-11 (indexes 3-10). Appointments are 16 to 49 days ago, three days apart, so the dates
    // of one doctor never collide even after moving off weekends. Each doctor uses a time of day the
    // test patient's seeded appointments never use, so they cannot share a slot with those either.
    private List<DemoReview> moreDemoReviews(List<User> patients) {
        Map<Integer, List<DemoRating>> ratingsByDoctor = new LinkedHashMap<>();
        // Radu Stan (Neurology): 4.8
        ratingsByDoctor.put(3, List.of(
                new DemoRating(5, "M-a ajutat enorm cu migrenele, după două luni de tratament nu mai am crize."),
                new DemoRating(5, "Explică foarte clar și are răbdare cu întrebările."),
                new DemoRating(4, "Medic foarte bun, dar programările se fac greu."),
                new DemoRating(5, null)));
        // Ioana Marin (Neurology): 3.7
        ratingsByDoctor.put(4, List.of(
                new DemoRating(4, "Consultație atentă, mi-a recomandat un plan de recuperare clar."),
                new DemoRating(3, "Competentă, dar am așteptat aproape o oră."),
                new DemoRating(4, null)));
        // Mihai Georgescu (Pediatrics): 12 reviews, 4.6
        ratingsByDoctor.put(5, List.of(
                new DemoRating(5, "Copilul meu a plecat zâmbind de la consultație. Foarte blând cu cei mici."),
                new DemoRating(5, "Ne-a răspuns la toate întrebările și ne-a dat sfaturi practice."),
                new DemoRating(4, "Bun medic, sala de așteptare era însă aglomerată."),
                new DemoRating(5, null),
                new DemoRating(5, "Diagnostic rapid și corect, fetița s-a făcut bine în câteva zile."),
                new DemoRating(4, "Recomand, deși consultația a fost cam scurtă."),
                new DemoRating(5, "Cel mai bun pediatru la care am fost până acum."),
                new DemoRating(3, "Corect, dar aș fi vrut mai multe explicații despre tratament."),
                new DemoRating(5, null),
                new DemoRating(4, "Atent și calm, copilul nu s-a speriat deloc."),
                new DemoRating(5, "Ne-a sunat a doua zi să întrebe cum se simte băiatul. Rar întâlnești așa ceva."),
                new DemoRating(5, "Profesionist și foarte cald cu copiii.")));
        // Ana Stoica (Pediatrics): 5.0
        ratingsByDoctor.put(6, List.of(
                new DemoRating(5, "A găsit în sfârșit cauza alergiei fiului meu."),
                new DemoRating(5, "Foarte bine pregătită și empatică."),
                new DemoRating(5, null)));
        // Vlad Constantin (Orthopedics): 4.3
        ratingsByDoctor.put(7, List.of(
                new DemoRating(4, "M-a pus pe picioare după o entorsă urâtă la fotbal."),
                new DemoRating(5, "Explică exact ce exerciții să faci și de ce."),
                new DemoRating(4, "Bun specialist, programul e cam încărcat."),
                new DemoRating(4, null)));
        // Cristina Munteanu (Ophthalmology): 1 review, not enough for an average
        ratingsByDoctor.put(8, List.of(
                new DemoRating(5, "Operația de cataractă a decurs perfect, văd din nou clar.")));
        // Bogdan Florea (Internal Medicine): 4.0
        ratingsByDoctor.put(9, List.of(
                new DemoRating(4, "Îmi urmărește diabetul de un an, mereu atent la analize."),
                new DemoRating(4, null),
                new DemoRating(3, "Consultație corectă, dar destul de grăbită."),
                new DemoRating(5, "Foarte bun la explicat tratamentul pe termen lung."),
                new DemoRating(4, "Recomand.")));
        // Laura Nistor (Internal Medicine): 4.7
        ratingsByDoctor.put(10, List.of(
                new DemoRating(5, "Mi-a făcut un plan de prevenție foarte bine pus la punct."),
                new DemoRating(4, "Amabilă și atentă la detalii."),
                new DemoRating(5, null)));
        // Paul Rusu (ENT, index 11) has no reviews on purpose.

        List<DemoReview> entries = new ArrayList<>();
        ratingsByDoctor.forEach((doctorIndex, ratings) -> {
            String time = doctorIndex % 2 == 0 ? "15:30" : "16:00";
            for (int i = 0; i < ratings.size(); i++) {
                User patient = patients.get((doctorIndex + i) % patients.size());
                entries.add(new DemoReview(patient, doctorIndex, -16 - 3 * i, time,
                        ratings.get(i).rating(), ratings.get(i).comment()));
            }
        });
        return entries;
    }

    private record DemoReview(User patient, int doctorIndex, int daysFromToday, String time,
                              int rating, String comment) {
    }

    private record DemoRating(int rating, String comment) {
    }

    private User demoPatient(String firstName, String lastName) {
        String email = (firstName + "." + lastName).toLowerCase(Locale.ROOT) + "@clinic.ro";
        seedUser(firstName, lastName, email, DEMO_PATIENT_PASSWORD, Role.PATIENT);
        return userRepository.findByEmail(email).orElseThrow();
    }

    private Appointment appointment(User patient, List<Doctor> doctors, int doctorIndex, int daysFromToday,
                                    String time, AppointmentStatus status, String reason) {
        LocalDateTime start = weekday(LocalDate.now(clock).plusDays(daysFromToday), daysFromToday < 0 ? -1 : 1)
                .atTime(LocalTime.parse(time));

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        // With fewer doctors than indexes, the list is reused from the beginning.
        appointment.setDoctor(doctors.get(doctorIndex % doctors.size()));
        appointment.setStartTime(start);
        appointment.setEndTime(start.plus(Appointment.DURATION));
        appointment.setStatus(status);
        appointment.setReason(reason);
        appointment.setCreatedAt(LocalDateTime.now(clock));
        return appointment;
    }

    // Moves a weekend date to the nearest weekday in the given direction (-1 = back, +1 = forward).
    private static LocalDate weekday(LocalDate date, int step) {
        while (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            date = date.plusDays(step);
        }
        return date;
    }

    private Doctor doctor(String firstName, String lastName, Specialty specialty, String bio,
                          List<DayOfWeek> days, int startHour, int endHour) {
        String email = (firstName + "." + lastName).toLowerCase(Locale.ROOT) + "@clinic.ro";

        Doctor doctor = new Doctor();
        doctor.setUser(buildUser(firstName, lastName, email, DOCTOR_PASSWORD, Role.DOCTOR));
        doctor.setSpecialty(specialty);
        doctor.setBio(bio);
        days.forEach(day -> doctor.addSchedule(day, LocalTime.of(startHour, 0), LocalTime.of(endHour, 0)));
        return doctor;
    }

    private User buildUser(String firstName, String lastName, String email, String password, Role role) {
        User user = new User();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        user.setCreatedAt(LocalDateTime.now());
        return user;
    }
}
