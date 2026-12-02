package com.alcw.service;

import com.alcw.dto.UpcomingEventRequest;
import com.alcw.model.Event;
import com.alcw.repository.EventRepository;
import com.alcw.util.EventPosterValidationTest;
import com.alcw.util.EventTimeUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventTimeValidationTest {

    private EventRepository eventRepository;
    private EventServiceImpl eventService;

    @BeforeEach
    void setUp() {
        eventRepository = mock(EventRepository.class);
        SequenceGeneratorService seqService = mock(SequenceGeneratorService.class);
        CloudinaryService cloudinaryService = mock(CloudinaryService.class);
        when(seqService.generateSequence(anyString())).thenReturn(1);
        when(cloudinaryService.uploadFile(any())).thenReturn("https://example.com/poster.png");
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        eventService = new EventServiceImpl(eventRepository, seqService, cloudinaryService, new ObjectMapper());
    }

    @Test
    void parseFlexibleTime_handles12HourAnd24HourFormats() {
        assertEquals(LocalTime.of(9, 30), EventTimeUtils.parseFlexibleTime("09:30"));
        assertEquals(LocalTime.of(17, 45), EventTimeUtils.parseFlexibleTime("17:45:00"));
        assertEquals(LocalTime.of(14, 30), EventTimeUtils.parseFlexibleTime("2:30 PM"));
        assertEquals(LocalTime.of(14, 30), EventTimeUtils.parseFlexibleTime("02:30pm"));
        assertEquals(LocalTime.of(0, 15), EventTimeUtils.parseFlexibleTime("12:15 AM"));
        assertEquals(LocalTime.of(12, 0), EventTimeUtils.parseFlexibleTime("12:00 PM"));
        assertNull(EventTimeUtils.parseFlexibleTime("  "));
        assertThrows(IllegalArgumentException.class, () -> EventTimeUtils.parseFlexibleTime("25:00"));
        assertThrows(IllegalArgumentException.class, () -> EventTimeUtils.parseFlexibleTime("13:00 PM"));
    }

    @Test
    void createUpcomingEvent_rejectsEndTimeNotAfterStartTime() throws IOException {
        UpcomingEventRequest req = new UpcomingEventRequest();
        req.setImage(new MockMultipartFile("image", "poster.png", "image/png", EventPosterValidationTest.createTestImageBytes(1280, 720, "png")));
        req.setTypeOfEvent("Workshop");
        req.setEventName("Art Law Workshop");
        req.setHostedBy(true);
        req.setEventType(true);
        req.setEventDate(LocalDate.of(2026, 12, 20));
        req.setEventStartTime(LocalTime.of(15, 0));
        req.setEventEndTime(LocalTime.of(14, 0));
        req.setEventOverview("Overview");
        req.setEventSpeakerOverview("Speaker");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> eventService.createUpcomingEvent(req));
        assertTrue(ex.getMessage().toLowerCase().contains("end time"));

        req.setEventEndTime(LocalTime.of(15, 0));
        assertThrows(IllegalArgumentException.class, () -> eventService.createUpcomingEvent(req));

        req.setEventEndTime(LocalTime.of(16, 30));
        Event created = eventService.createUpcomingEvent(req);
        assertEquals(LocalTime.of(15, 0), created.getEventStartTime());
        assertEquals(LocalTime.of(16, 30), created.getEventEndTime());
    }

    @Test
    void updateUpcomingEvent_validatesAgainstExistingStartTime() {
        Event existing = new Event();
        existing.setEventId("ALCWBEID0025");
        existing.setStatus(true);
        existing.setEventStartTime(LocalTime.of(16, 0));
        existing.setEventEndTime(LocalTime.of(18, 0));
        when(eventRepository.findByEventId("ALCWBEID0025")).thenReturn(Optional.of(existing));

        UpcomingEventRequest partialUpdate = new UpcomingEventRequest();
        partialUpdate.setEventEndTime(LocalTime.of(15, 30));

        assertThrows(IllegalArgumentException.class, () -> eventService.updateUpcomingEvent("ALCWBEID0025", partialUpdate));
    }
}
