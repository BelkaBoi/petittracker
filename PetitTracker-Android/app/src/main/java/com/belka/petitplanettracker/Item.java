package com.belka.petitplanettracker;

public final class Item {
    public final int id;
    public final String name;
    public final String shortName;

    private Item(int id, String name, String shortName) {
        this.id = id;
        this.name = name;
        this.shortName = shortName;
    }

    public static final Item[] ALL = {
        new Item(30136, "Meteorite Ore", "Ore"),
        new Item(30113, "Dracaena Wood", "Wood"),
        new Item(30031, "Tree Sap", "Sap"),
        new Item(30115, "Frostpine Wood", "Frost"),
        new Item(30106, "Ginkgo Wood", "Ginkgo"),
        new Item(30107, "Fir Wood", "Fir"),
    };

    public static Item byId(int id) {
        for (Item item : ALL) {
            if (item.id == id) {
                return item;
            }
        }
        return null;
    }
}
