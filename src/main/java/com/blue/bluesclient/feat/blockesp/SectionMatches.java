package com.blue.bluesclient.feat.blockesp;

import java.util.BitSet;

/** A compact section index. Client edits made after capture take precedence over the worker. */
final class SectionMatches {
    private BitSet matches = new BitSet(0);
    private BitSet edits;

    void edit(int index, boolean present, boolean scanning) {
        matches.set(index, present);
        if (scanning) {
            if (edits == null) edits = new BitSet();
            edits.set(index);
        }
    }

    void replace(BitSet result) {
        if (edits != null) {
            result.andNot(edits);
            edits.and(matches);
            result.or(edits);
            edits = null;
        }
        matches = result;
    }

    void clear() {
        matches.clear();
        edits = null;
    }

    boolean isEmpty() {
        return matches.isEmpty();
    }

    int next(int from) {
        return matches.nextSetBit(from);
    }
}
