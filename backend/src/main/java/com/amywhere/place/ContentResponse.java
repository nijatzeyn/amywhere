package com.amywhere.place;

import java.util.List;

/** Events, risks and local fees are added here when they are built; absent is not the same as none. */
public record ContentResponse(List<PlaceResponse> places) {
}
