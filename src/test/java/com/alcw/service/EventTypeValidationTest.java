package com.alcw.service;

import com.alcw.dto.UpcomingEventRequest;
import com.alcw.model.Event;
import com.alcw.repository.EventRepository;
import com.alcw.util.EventPosterValidationTest;
import com.alcw.util.EventTypeConstants;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventTypeValidationTest {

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
    void allowedTypes_exactOrderAndValidation() {
        assertEquals(
                List.of(
                        "Workshop",
                        "Webinar",
                        "Seminar",
                        "Moot Court",
                        "Exhibition",
                        "In Conversation With Session",
                        "Podcast",
                        "Others"
                ),
                EventTypeConstants.ALLOWED_EVENT_TYPES
        );
        assertEquals("Webinar", EventTypeConstants.normalizeAndValidate("  webinar "));
        assertEquals("In Conversation With Session", EventTypeConstants.normalizeAndValidate("in conversation with session"));
        assertThrows(IllegalArgumentException.class, () -> EventTypeConstants.normalizeAndValidate("Hackathon"));
        assertThrows(IllegalArgumentException.class, () -> EventTypeConstants.normalizeAndValidate("  "));
    }

    @Test
    void createUpcomingEvent_rejectsValuesOutsideAllowedList() throws IOException {
        UpcomingEventRequest req = new UpcomingEventRequest();
        req.setImage(new MockMultipartFile("image", "poster.png", "image/png", EventPosterValidationTest.createTestImageBytes(1280, 720, "png")));
        req.setTypeOfEvent("Invalid Type");
        req.setEventName("Sample Event");
        req.setHostedBy(true);
        req.setEventType(true);
        req.setEventDate(LocalDate.of(2026, 12, 25));
        req.setEventStartTime(LocalTime.of(10, 0));
        req.setEventEndTime(LocalTime.of(11, 0));
        req.setEventOverview("Overview");
        req.setEventSpeakerOverview("Speaker");

        assertThrows(IllegalArgumentException.class, () -> eventService.createUpcomingEvent(req));

        req.setTypeOfEvent("Moot Court");
        Event created = eventService.createUpcomingEvent(req);
        assertEquals("Moot Court", created.getTypeOfEvent());
    }

    @Test
    void searchEvents_handlesLegacyTypesUnderOthersFilterWithoutLosingData() {
        Event legacy = new Event();
        legacy.setEventId("ALCWBEID0024");
        legacy.setTypeOfEvent("test _event_01");

        Event webinar = new Event();
        webinar.setEventId("ALCWBEID0014");
        webinar.setTypeOfEvent("Webinar ");

        when(eventRepository.findAll()).thenReturn(List.of(legacy, webinar));

        List<Event> webinars = eventService.searchEvents(null, "all", "Webinar");
        assertEquals(1, webinars.size());
        assertEquals("ALCWBEID0014", webinars.get(0).getEventId());

        List<Event> others = eventService.searchEvents(null, "all", "Others");
        assertEquals(1, others.size());
        assertEquals("ALCWBEID0024", others.get(0).getEventId());
    }
}
