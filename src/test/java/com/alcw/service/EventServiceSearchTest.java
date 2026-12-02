package com.alcw.service;

import com.alcw.model.Event;
import com.alcw.repository.EventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EventServiceSearchTest {

    private EventRepository eventRepository;
    private EventServiceImpl eventService;
    private Event upcomingEvent;
    private Event archivedEvent;

    @BeforeEach
    void setUp() {
        eventRepository = mock(EventRepository.class);
        eventService = new EventServiceImpl(
                eventRepository,
                mock(SequenceGeneratorService.class),
                mock(CloudinaryService.class),
                new ObjectMapper()
        );

        upcomingEvent = new Event();
        upcomingEvent.setEventId("ALCWBEID0024");
        upcomingEvent.setStatus(true);
        upcomingEvent.setEventName("Copyright in Digital Art");
        upcomingEvent.setEventSpeakerOverview("Adv. Meera Nair is an IP specialist in Bengaluru.");

        archivedEvent = new Event();
        archivedEvent.setEventId("ALCWBEID0014");
        archivedEvent.setStatus(false);
        archivedEvent.setEventName("Paper to Practice");
        archivedEvent.setArchievedEventName("Heritage Conservation in the Trenches");
        archivedEvent.setArchievedEventSpeakerName("Dr. Subha Majumdar");
        archivedEvent.setEventSpeakerOverview("Superintending Archaeologist, ASI.");

        when(eventRepository.findAll()).thenReturn(List.of(upcomingEvent, archivedEvent));
        when(eventRepository.findByStatus(true)).thenReturn(List.of(upcomingEvent));
        when(eventRepository.findByStatus(false)).thenReturn(List.of(archivedEvent));
    }

    @Test
    void searchEvents_emptyOrWhitespaceQueryReturnsFullList() {
        assertEquals(2, eventService.searchEvents(null, null).size());
        assertEquals(2, eventService.searchEvents("   \t  ", "all").size());
    }

    @Test
    void searchEvents_matchesTopicCaseInsensitiveAndPartial() {
        List<Event> results = eventService.searchEvents("digital", null);
        assertEquals(1, results.size());
        assertEquals("ALCWBEID0024", results.get(0).getEventId());

        List<Event> archivedTopicResults = eventService.searchEvents("TRENCHES", null);
        assertEquals(1, archivedTopicResults.size());
        assertEquals("ALCWBEID0014", archivedTopicResults.get(0).getEventId());
    }

    @Test
    void searchEvents_matchesSpeakerAndIgnoresExtraWhitespace() {
        List<Event> archivedSpeaker = eventService.searchEvents("  subha   majumdar  ", null);
        assertEquals(1, archivedSpeaker.size());
        assertEquals("ALCWBEID0014", archivedSpeaker.get(0).getEventId());

        List<Event> upcomingSpeaker = eventService.searchEvents("  meera    nair ", null);
        assertEquals(1, upcomingSpeaker.size());
        assertEquals("ALCWBEID0024", upcomingSpeaker.get(0).getEventId());
    }

    @Test
    void searchEvents_escapesRegexCharactersAndDoesNotInject() {
        assertTrue(eventService.searchEvents(".*", null).isEmpty());
        assertTrue(eventService.searchEvents("[a-z]+", null).isEmpty());
        assertTrue(eventService.searchEvents("(art)$", null).isEmpty());
    }

    @Test
    void searchEvents_combinesStatusFilterAndReturnsEmptyOnNoMatch() {
        assertTrue(eventService.searchEvents("subha", "upcoming").isEmpty());
        assertEquals(1, eventService.searchEvents("subha", "archived").size());
        assertTrue(eventService.searchEvents("nonexistent speaker", null).isEmpty());
    }

    @Test
    void searchEvents_stillMatchesEventCodeAsBonus() {
        List<Event> byCode = eventService.searchEvents("alcwbeid0014", null);
        assertEquals(1, byCode.size());
        assertEquals("ALCWBEID0014", byCode.get(0).getEventId());
    }
}
