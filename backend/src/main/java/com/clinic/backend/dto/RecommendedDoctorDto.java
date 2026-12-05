package com.clinic.backend.dto;

import java.util.List;

// A doctor of the recommended specialty together with their first free slots,
// so the chat page can show "Book" buttons without another request.
public record RecommendedDoctorDto(
        DoctorDto doctor,
        List<TimeSlotDto> freeSlots
) {
}
