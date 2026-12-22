/**
 * PixelBoard - Gboard Enhancement Mod
 *
 * Maintained and customized by Akshay Kadam (@Akshayykadam)
 * Repository: https://github.com/Akshayykadam/PixelBoard
 * Licensed under the GNU General Public License v3.0 (GPLv3)
 */
package com.akshaykadam.pixelboard.extension.keyboard;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Computes non-clashing "Words above the letters" placements (up to {@link #MAX_WORDS})
 * and renders lightweight, high-contrast pills directly above the next-letter keys with
 * zero per-frame allocations inside {@link #drawOverlay}.
 */
public final class PixelBoardKeyWordOverlay {
    public static final int MAX_WORDS = 5;

    /**
     * Normalized key geometry entry used for deterministic overlay placement.
     */
    public static final class KeySlot {
        public final String label;
        public final String foldedLabel;
        public final int row;
        public final int col;
        public final float centerX;
        public final float topY;

        public KeySlot(String label, int row, int col, float centerX, float topY) {
            this.label = label == null ? "" : label;
            this.foldedLabel = foldChar(this.label);
            this.row = row;
            this.col = col;
            this.centerX = centerX;
            this.topY = topY;
        }
    }

    /**
     * Resolved candidate word placement attached to a matching next-letter key.
     */
    public static final class Placement {
        public final String word;
        public final String typedPrefix;
        public final String completionTail;
        public final KeySlot keySlot;
        public final int candidateIndex;

        public Placement(String word, String typedPrefix, String completionTail,
                KeySlot keySlot, int candidateIndex) {
            this.word = word;
            this.typedPrefix = typedPrefix;
            this.completionTail = completionTail;
            this.keySlot = keySlot;
            this.candidateIndex = candidateIndex;
        }
    }

    private static final class MutableEntry {
        String typedPrefix = "";
        String completionTail = "";
        float centerX;
        float topY;
        boolean highlighted;
    }

    private final MutableEntry[] entries = new MutableEntry[MAX_WORDS];
    private int activeCount = 0;

    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint prefixPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();

    public PixelBoardKeyWordOverlay() {
        for (int i = 0; i < MAX_WORDS; i++) {
            entries[i] = new MutableEntry();
        }
        pillPaint.setStyle(Paint.Style.FILL);
        borderPaint.setStyle(Paint.Style.STROKE);
        prefixPaint.setFakeBoldText(true);
    }

    public void setPlacements(List<Placement> placements) {
        applyPlacementsIfChanged(placements);
    }

    /**
     * Updates pre-allocated overlay slots only when the placement content or geometry changed.
     *
     * @return {@code true} if the overlay contents changed and a redraw is needed.
     */
    public boolean applyPlacementsIfChanged(List<Placement> placements) {
        int count = placements == null ? 0 : Math.min(MAX_WORDS, placements.size());
        boolean changed = (this.activeCount != count);
        if (!changed) {
            for (int i = 0; i < count; i++) {
                Placement p = placements.get(i);
                MutableEntry e = entries[i];
                boolean hl = (p.candidateIndex == 1 || p.candidateIndex == 0);
                if (!e.typedPrefix.equals(p.typedPrefix)
                        || !e.completionTail.equals(p.completionTail)
                        || Float.compare(e.centerX, p.keySlot.centerX) != 0
                        || Float.compare(e.topY, p.keySlot.topY) != 0
                        || e.highlighted != hl) {
                    changed = true;
                    break;
                }
            }
        }
        if (!changed) {
            return false;
        }
        this.activeCount = count;
        for (int i = 0; i < count; i++) {
            Placement p = placements.get(i);
            MutableEntry e = entries[i];
            e.typedPrefix = p.typedPrefix;
            e.completionTail = p.completionTail;
            e.centerX = p.keySlot.centerX;
            e.topY = p.keySlot.topY;
            e.highlighted = (p.candidateIndex == 1 || p.candidateIndex == 0);
        }
        return true;
    }

    public void clear() {
        activeCount = 0;
    }

    public boolean clearIfNonEmpty() {
        if (activeCount == 0) {
            return false;
        }
        activeCount = 0;
        return true;
    }

    public int getActiveCount() {
        return activeCount;
    }

    /**
     * Draws up to {@link #MAX_WORDS} floating candidate pills above next-letter keys.
     * Allocates zero objects per frame.
     */
    public void drawOverlay(Canvas canvas, int canvasWidth, boolean darkTheme,
            int accentColor, float density) {
        if (canvas == null || activeCount <= 0 || canvasWidth <= 0) {
            return;
        }
        float d = Math.max(1f, density);
        float textSize = 11.5f * d;
        prefixPaint.setTextSize(textSize);
        tailPaint.setTextSize(textSize);
        borderPaint.setStrokeWidth(1.25f * d);

        int bgColor = darkTheme ? Color.argb(232, 16, 20, 32) : Color.argb(242, 255, 255, 255);
        int borderColor = darkTheme
                ? Color.argb(175, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                : Color.argb(175, 45, 70, 145);
        int tailColor = darkTheme ? Color.rgb(241, 245, 249) : Color.rgb(15, 23, 42);
        int prefixColor = darkTheme ? accentColor : Color.rgb(29, 78, 216);

        pillPaint.setColor(bgColor);
        borderPaint.setColor(borderColor);
        prefixPaint.setColor(prefixColor);
        tailPaint.setColor(tailColor);

        float padX = 7f * d;
        float pillHeight = 20f * d;
        float verticalOffset = 14f * d;
        float baselineOffset = pillHeight * 0.68f;
        float radius = 6f * d;

        for (int i = 0; i < activeCount; i++) {
            MutableEntry e = entries[i];
            float prefixWidth = prefixPaint.measureText(e.typedPrefix);
            float tailWidth = tailPaint.measureText(e.completionTail);
            float totalWidth = Math.max(24f * d, prefixWidth + tailWidth + padX * 2f);

            float left = e.centerX - totalWidth * 0.5f;
            left = Math.max(4f * d, Math.min(canvasWidth - totalWidth - 4f * d, left));
            float top = Math.max(2f * d, e.topY - verticalOffset - pillHeight * 0.5f);
            pillRect.set(left, top, left + totalWidth, top + pillHeight);

            canvas.drawRoundRect(pillRect, radius, radius, pillPaint);
            canvas.drawRoundRect(pillRect, radius, radius, borderPaint);

            float textY = top + baselineOffset;
            float textX = left + padX;
            if (!e.typedPrefix.isEmpty()) {
                canvas.drawText(e.typedPrefix, textX, textY, prefixPaint);
            }
            if (!e.completionTail.isEmpty()) {
                canvas.drawText(e.completionTail, textX + prefixWidth, textY, tailPaint);
            }
        }
    }

    /**
     * Pure deterministic placement algorithm:
     * - Prioritizes center candidate slot (index 1 when &ge; 2 candidates) first, then remaining slots.
     * - Candidate word must start with {@code typedPrefix} (case/diacritic folded).
     * - Maps next letter after {@code typedPrefix.length()} to its QWERTY key.
     * - Avoids duplicate letters, duplicate words, and side-by-side adjacent keys in the same row.
     * - Caps placed pills at {@link #MAX_WORDS} (5).
     */
    public static List<Placement> computePlacements(
            List<KeySlot> keySlots,
            String typedPrefix,
            List<String> candidates,
            int maxWords) {
        if (keySlots == null || keySlots.isEmpty() || candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        int limit = Math.max(1, Math.min(MAX_WORDS, maxWords));
        String prefix = typedPrefix == null ? "" : typedPrefix;
        String foldedPrefix = foldString(prefix);
        int prefixLen = prefix.length();

        List<Integer> order = new ArrayList<Integer>(candidates.size());
        if (candidates.size() >= 2) {
            order.add(Integer.valueOf(1));
        }
        for (int i = 0; i < candidates.size(); i++) {
            if (!(candidates.size() >= 2 && i == 1)) {
                order.add(Integer.valueOf(i));
            }
        }

        List<Placement> result = new ArrayList<Placement>(limit);
        List<String> usedWords = new ArrayList<String>(limit);
        List<KeySlot> usedSlots = new ArrayList<KeySlot>(limit);

        for (int o = 0; o < order.size(); o++) {
            if (result.size() >= limit) {
                break;
            }
            int candIndex = order.get(o).intValue();
            String word = candidates.get(candIndex);
            if (word == null || word.isEmpty() || word.indexOf(' ') >= 0) {
                continue;
            }
            String foldedWord = foldString(word);
            if (usedWords.contains(foldedWord)) {
                continue;
            }
            if (word.length() <= prefixLen) {
                continue;
            }
            String wordPrefix = word.substring(0, prefixLen);
            if (!foldString(wordPrefix).equals(foldedPrefix)) {
                continue;
            }
            int nextCp = word.codePointAt(prefixLen);
            if (!Character.isLetter(nextCp)) {
                continue;
            }
            String nextFolded = foldChar(new String(Character.toChars(nextCp)));
            KeySlot slot = findKeySlot(keySlots, nextFolded);
            if (slot == null) {
                continue;
            }
            if (isUsedOrAdjacent(usedSlots, slot)) {
                continue;
            }
            usedWords.add(foldedWord);
            usedSlots.add(slot);
            result.add(new Placement(
                    word,
                    word.substring(0, prefixLen),
                    word.substring(prefixLen),
                    slot,
                    candIndex
            ));
        }
        return result;
    }

    private static KeySlot findKeySlot(List<KeySlot> slots, String foldedLetter) {
        for (int i = 0; i < slots.size(); i++) {
            KeySlot slot = slots.get(i);
            if (slot != null && foldedLetter.equals(slot.foldedLabel)) {
                return slot;
            }
        }
        return null;
    }

    private static boolean isUsedOrAdjacent(List<KeySlot> usedSlots, KeySlot candidate) {
        for (int i = 0; i < usedSlots.size(); i++) {
            KeySlot existing = usedSlots.get(i);
            if (existing.foldedLabel.equals(candidate.foldedLabel)) {
                return true;
            }
            if (existing.row == candidate.row && Math.abs(existing.col - candidate.col) <= 1) {
                return true;
            }
        }
        return false;
    }

    private static String foldString(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().toLowerCase(Locale.US);
    }

    private static String foldChar(String label) {
        if (label == null || label.isEmpty()) {
            return "";
        }
        return label.trim().toLowerCase(Locale.US);
    }
}
