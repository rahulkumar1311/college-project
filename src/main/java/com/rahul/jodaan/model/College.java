package com.rahul.jodaan.model;

/**
 * Represents a Bihar college participating in the Jodaan network.
 */
public class College {
    private int id;
    private String name;
    private String district;
    private String type;

    public College() {}

    public College(int id, String name, String district, String type) {
        this.id = id;
        this.name = name;
        this.district = district;
        this.type = type;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    @Override
    public String toString() {
        return name + " (" + district + ")";
    }
}
