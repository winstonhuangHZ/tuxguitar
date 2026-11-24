package app.tuxguitar.graphics.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.resource.UIPainter;
import app.tuxguitar.ui.resource.UIResourceFactory;

public class TestDrumNotation {

	private final TGFactoryImpl factory = new TGFactoryImpl();
	private final TGSongManager manager = new TGSongManager(factory);
	private final TGSong song = factory.newSong();
	private final TGLayoutStyles styles = new TGLayoutStyles();
	private final TGResourceBuffer buffer = new TGResourceBuffer();
	private final UIResourceFactory resources = (UIResourceFactory) Proxy.newProxyInstance(
			UIResourceFactory.class.getClassLoader(), new Class<?>[] { UIResourceFactory.class },
			(proxy, method, args) -> noOpResource(method.getReturnType()));
	private final TGController controller = new TGController() {
		public UIResourceFactory getResourceFactory() { return resources; }
		public TGResourceBuffer getResourceBuffer() { return buffer; }
		public TGSongManager getSongManager() { return manager; }
		public TGSong getSong() { return song; }
		public TGLayoutStyles getStyles() { return styles; }
		public int getTrackSelection() { return -1; }
		public boolean isRunning(TGBeat beat) { return false; }
		public boolean isRunning(TGMeasure measure) { return false; }
		public boolean isLoopSHeader(TGMeasureHeader header) { return false; }
		public boolean isLoopEHeader(TGMeasureHeader header) { return false; }
	};

	private static Object noOpResource(Class<?> type) {
		return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (p, m, args) -> {
			if (m.getReturnType() == boolean.class) return false;
			if (m.getReturnType() == int.class) return 0;
			if (m.getReturnType() == float.class) return 0f;
			return null;
		});
	}

	private TGTrack track(boolean percussion, int channelId) {
		TGChannel channel = factory.newChannel();
		channel.setChannelId(channelId);
		if (percussion) channel.setBank(TGChannel.DEFAULT_PERCUSSION_BANK);
		song.addChannel(channel);
		TGTrack track = factory.newTrack();
		track.setChannelId(channelId);
		track.setStrings(percussion ? manager.createPercussionStrings(6) : manager.createDefaultInstrumentStrings());
		song.addTrack(track);
		return track;
	}

	private TGLayout layout(int style) {
		styles.setScoreLineSpacing(10);
		styles.setStringSpacing(10);
		styles.setLineWidths(new float[] { 1, 1, 2, 3, 4, 5 });
		styles.setDurationWidths(new float[] { 18, 18, 16, 15, 14 });
		TGLayout layout = new TGLayoutHorizontal(controller, style);
		layout.loadStyles();
		return layout;
	}

	private static final class RecordingPainter {
		final List<String> calls = new ArrayList<>();
		final UIPainter painter = (UIPainter) Proxy.newProxyInstance(UIPainter.class.getClassLoader(),
				new Class<?>[] { UIPainter.class }, (proxy, method, args) -> {
					calls.add(method.getName());
					if (method.getReturnType() == boolean.class) return false;
					if (method.getReturnType() == float.class) return 10f;
					return null;
				});
		long count(String name) { return calls.stream().filter(name::equals).count(); }
	}

	@Test
	public void percussionUsesFiveLinesWhenScoreAndTabAreEnabled() {
		TGTrack drums = track(true, 1);
		TGTrack guitar = track(false, 2);
		TGLayout layout = layout(TGLayout.DISPLAY_SCORE | TGLayout.DISPLAY_TABLATURE);
		assertEquals(TGLayout.DISPLAY_SCORE, layout.getStyle(drums));
		assertEquals(TGLayout.DISPLAY_SCORE | TGLayout.DISPLAY_TABLATURE, layout.getStyle(guitar));
		RecordingPainter drumPainter = new RecordingPainter();
		layout.paintLines((TGTrackImpl) drums, new TGTrackSpacing(layout, drums), drumPainter.painter, 0, 0, 100);
		assertEquals(5, drumPainter.count("lineTo"));
		RecordingPainter guitarPainter = new RecordingPainter();
		layout.paintLines((TGTrackImpl) guitar, new TGTrackSpacing(layout, guitar), guitarPainter.painter, 0, 0, 100);
		assertEquals(11, guitarPainter.count("lineTo"));
		layout.setStyle(TGLayout.DISPLAY_TABLATURE);
		RecordingPainter tabPainter = new RecordingPainter();
		layout.paintLines((TGTrackImpl) drums, new TGTrackSpacing(layout, drums), tabPainter.painter, 0, 0, 100);
		assertEquals(6, tabPainter.count("lineTo"));
	}

	@Test
	public void commonKitPositionsAndDirectEntryFollowTheDrumMap() {
		TGDrumMap map = new TGDrumMap();
		assertEquals(6, map.getPosition(35));
		assertEquals(6, map.getPosition(36));
		assertEquals(2, map.getPosition(38));
		assertEquals(-2, map.getPosition(42));
		assertEquals(-2, map.getPosition(46));
		assertEquals(8, map.getPosition(44));
		assertEquals(-1, map.getPosition(51));
		assertEquals(-3, map.getPosition(49));
		assertEquals(TGDrumMap.KIND_CYMBAL | TGDrumMap.KIND_OPEN, map.getRenderType(46));
		assertEquals(TGDrumMap.KIND_CYMBAL, map.getRenderType(42));
		for (int position = -6; position <= 8; position++) {
			int value = map.getDefaultNoteAtPosition(position);
			if (value >= 0) assertEquals(position, map.getPosition(value));
		}
	}

	@Test
	public void noteheadUsesSoundingMidiValueAndShowsOpenAndGhostSymbols() throws Exception {
		TGTrack drums = track(true, 1);
		TGLayout layout = layout(TGLayout.DISPLAY_SCORE | TGLayout.DISPLAY_TABLATURE);
		TGMeasure measure = factory.newMeasure(factory.newHeader());
		drums.addMeasure(measure);
		TGBeat beat = factory.newBeat();
		measure.addBeat(beat);
		TGNoteImpl note = (TGNoteImpl) factory.newNote();
		note.setString(1);
		// The rendered position and the notehead must agree even if a stored string is nonzero.
		drums.getString(1).setValue(2);
		note.setValue(44); // sounding key 46: open hi-hat
		beat.getVoice(0).addNote(note);
		beat.getVoice(0).getDuration().setValue(TGDuration.QUARTER);
		assertEquals(-2, TGNotation.computePosition(layout, note));
		Method paint = TGNoteImpl.class.getDeclaredMethod("paintPercussionScoreNote", TGLayout.class, UIPainter.class, float.class, float.class);
		paint.setAccessible(true);
		RecordingPainter ordinary = new RecordingPainter();
		paint.invoke(note, layout, ordinary.painter, 0f, 0f);
		assertEquals(2, ordinary.count("lineTo"));
		assertEquals(1, ordinary.count("addCircle")); // open marker
		note.getEffect().setGhostNote(true);
		RecordingPainter ghost = new RecordingPainter();
		paint.invoke(note, layout, ghost.painter, 0f, 0f);
		assertEquals(ordinary.count("cubicTo") + 2, ghost.count("cubicTo"));
		beat.getVoice(0).getDuration().setValue(TGDuration.HALF);
		RecordingPainter half = new RecordingPainter();
		paint.invoke(note, layout, half.painter, 0f, 0f);
		assertEquals(2, half.count("addCircle")); // open marker and duration circle
		assertTrue(half.count("lineTo") >= 2);
	}

	@Test
	public void scoreSelectionFindsTheDrumHeadInsteadOfAnInvisibleString() {
		TGTrack drums = track(true, 1);
		TGLayout layout = layout(TGLayout.DISPLAY_SCORE | TGLayout.DISPLAY_TABLATURE);
		TGMeasureImpl measure = (TGMeasureImpl) factory.newMeasure(factory.newHeader());
		drums.addMeasure(measure);
		measure.setTs(new TGTrackSpacing(layout, drums));
		TGBeat beat = factory.newBeat();
		measure.addBeat(beat);
		TGNoteImpl kick = (TGNoteImpl) factory.newNote();
		kick.setValue(35);
		kick.setString(6);
		beat.getVoice(0).addNote(kick);
		TGNoteImpl snare = (TGNoteImpl) factory.newNote();
		snare.setValue(38);
		snare.setString(4);
		beat.getVoice(0).addNote(snare);
		assertSame(drums.getString(6), TGNotation.findPercussionString(layout, measure, beat, 35f));
		assertSame(drums.getString(4), TGNotation.findPercussionString(layout, measure, beat, 15f));
		assertNull(TGNotation.findPercussionString(layout, measure, beat, 50f));
	}

	@Test
	public void unmappedSoundsReserveSpaceForSeparateMidiLabels() throws Exception {
		TGTrack drums = track(true, 1);
		TGLayout layout = layout(TGLayout.DISPLAY_SCORE | TGLayout.DISPLAY_TABLATURE);
		TGMeasure measure = factory.newMeasure(factory.newHeader());
		drums.addMeasure(measure);
		TGBeat beat = factory.newBeat();
		measure.addBeat(beat);
		TGNoteImpl first = (TGNoteImpl) factory.newNote();
		first.setValue(60);
		first.setString(1);
		beat.getVoice(0).addNote(first);
		TGNoteImpl second = (TGNoteImpl) factory.newNote();
		second.setValue(61);
		second.setString(2);
		beat.getVoice(0).addNote(second);
		assertTrue((layout.getDrumMap().getRenderType(60) & TGDrumMap.KIND_UNMAPPED) != 0);
		assertTrue(first.getEffectWidth(layout) > 0);
		assertTrue(second.getEffectWidth(layout) > first.getEffectWidth(layout));
		Method paint = TGNoteImpl.class.getDeclaredMethod("paintPercussionScoreNote", TGLayout.class, UIPainter.class, float.class, float.class);
		paint.setAccessible(true);
		RecordingPainter painter = new RecordingPainter();
		paint.invoke(first, layout, painter.painter, 0f, 0f);
		assertTrue(painter.count("cubicTo") > 4); // notehead plus MIDI-number glyphs
	}
}
