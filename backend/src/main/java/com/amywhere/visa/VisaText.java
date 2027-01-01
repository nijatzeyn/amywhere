package com.amywhere.visa;

import java.util.List;

/** The parts of a rule that are written in one language. Everything except {@code notes} may be null. */
record VisaText(String type, String applyAt, String passportValidity, List<String> notes) {
}
