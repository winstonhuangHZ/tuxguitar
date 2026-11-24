package app.tuxguitar.graphics.control;

import app.tuxguitar.util.TGMusicKeyUtils;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGString;

public class TGNotation {

	// TODO: move these clef-specific attributes in a dedicated class representing Clef object
	private static final int SCORE_CLEF_OFFSETS[] = new int[]{30, 18, 22, 24};

	public static int computePosition(TGLayout layout, TGNoteImpl note) {
		int noteValue = layout.getSongManager().getMeasureManager().getRealNoteValue(note);

		if (note.getMeasureImpl().getTrack().isPercussion()) {
			return layout.getDrumMap().getPosition(noteValue);
		}
		int clefPosition = SCORE_CLEF_OFFSETS[note.getMeasureImpl().getClef() - 1];
		int keySignature = note.getMeasureImpl().getKeySignature();
		int noteIndex = TGMusicKeyUtils.noteIndex(noteValue, keySignature, note.isAltEnharmonic());
		int noteOctave = TGMusicKeyUtils.noteOctave(noteValue, keySignature, note.isAltEnharmonic());
		return (clefPosition - noteIndex - 7*noteOctave);
	}

	/** Find an existing drum head near an absolute y-coordinate in a painted measure. */
	public static TGString findPercussionString(TGLayout layout, TGMeasureImpl measure, TGBeat beat, float y) {
		float lineSpacing = layout.getScoreLineSpacing();
		float staffY = measure.getPosY() + measure.getTs().getPosition(TGTrackSpacing.POSITION_SCORE_MIDDLE_LINES);
		float bestDistance = lineSpacing / 2f;
		TGString closest = null;
		for (int i = 0; i < beat.countVoices(); i++) {
			for (TGNote note : beat.getVoice(i).getNotes()) {
				float noteY = staffY + (computePosition(layout, (TGNoteImpl) note) + 1) * lineSpacing / 2f;
				float distance = Math.abs(y - noteY);
				if (distance < bestDistance) {
					bestDistance = distance;
					closest = measure.getTrack().getString(note.getString());
				}
			}
		}
		return closest;
	}
}
