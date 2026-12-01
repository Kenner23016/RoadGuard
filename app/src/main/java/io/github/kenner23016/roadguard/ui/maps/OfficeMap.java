package io.github.kenner23016.roadguard.ui.maps;

/** Coordinates and tile style for the existing RoadGuard office marker. */
public final class OfficeMap {
    public static final double LATITUDE = 13.9924;
    public static final double LONGITUDE = -89.5633;
    public static final double ZOOM = 17;
    public static final String TILE_URL = "https://tile.openstreetmap.org/{z}/{x}/{y}.png";
    public static final String COPYRIGHT_URL = "https://www.openstreetmap.org/copyright";

    private OfficeMap() {}

    public static String styleJson() {
        return "{\"version\":8,\"name\":\"RoadGuard OpenStreetMap\","
                + "\"sources\":{\"osm\":{\"type\":\"raster\","
                + "\"tiles\":[\""
                + TILE_URL
                + "\"],\"tileSize\":256,\"minzoom\":0,\"maxzoom\":19,"
                + "\"attribution\":\"© OpenStreetMap contributors\"}},"
                + "\"layers\":[{\"id\":\"osm-map\",\"type\":\"raster\",\"source\":\"osm\"}]}";
    }
}
