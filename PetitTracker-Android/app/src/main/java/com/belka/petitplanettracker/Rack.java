package com.belka.petitplanettracker;

public final class Rack {
    public final int itemId;
    public final String itemName;
    public final String planet;
    public final String code;
    public final int amount;
    public final int price;
    public final String key;

    public Rack(int itemId, String itemName, String planet, String code, int amount, int price, String key) {
        this.itemId = itemId;
        this.itemName = itemName;
        this.planet = planet;
        this.code = code;
        this.amount = amount;
        this.price = price;
        this.key = key;
    }
}
