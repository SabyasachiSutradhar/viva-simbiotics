/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.utils.tools;

import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 28/02/16.
 */
public class Units {

    // the base unit which the simulator works with for the length, mass and time
    private static String base_length_unit;
    private static String base_mass_unit;
    private static String base_time_unit;
    private static String base_temperature_unit;
    private static String base_volume_unit;

    // maps of length units (string) to their numerical representation (double)
    private static HashMap<String, Double> length_unit_libary = new HashMap<>();
    private static HashMap<String, Double> mass_unit_libary = new HashMap<>();
    private static HashMap<String, Double> time_unit_libary = new HashMap<>();
    private static HashMap<String, Double> volume_unit_library = new HashMap<>();

    /** Get the conversion factor for a given length unit against the base length unit **/
    public static double convertLength(String length_unit){
        Double value = 1.0;
        String unit = base_length_unit;
        for(Map.Entry<String, Double> unit_mapper : length_unit_libary.entrySet())
            if(length_unit.contains(unit_mapper.getKey())){
                unit = unit_mapper.getKey();
                value = length_unit_libary.get(unit) / length_unit_libary.get(base_length_unit);
            }
        return checkInversion(length_unit, unit, value);
    }

    /** Get the conversion factor for a given mass unit against the mass length unit **/
    public static double convertMass(String mass_unit){
        Double value = 1.0;
        String unit = base_mass_unit;
        for(Map.Entry<String, Double> unit_mapper : mass_unit_libary.entrySet())
            if(mass_unit.contains(unit_mapper.getKey())){
                unit = unit_mapper.getKey();
                value = mass_unit_libary.get(unit) / mass_unit_libary.get(base_mass_unit);
            }
        return checkInversion(mass_unit, unit, value);
    }

    /** Get the conversion factor for a given time unit against the base time unit **/
    public static double convertTime(String time_unit){
        Double value = 1.0;
        String unit = base_time_unit;
        for(Map.Entry<String, Double> unit_mapper : time_unit_libary.entrySet())
            if(time_unit.contains(unit_mapper.getKey())){
                unit = unit_mapper.getKey();
                value = time_unit_libary.get(unit) / time_unit_libary.get(base_time_unit);
            }
        return checkInversion(time_unit, unit, value);
    }

    /** Get the conversion factor for a given volume unit against the base volume unit **/
    public static double convertVolume(String volume_unit){
        Double value = 1.0;
        String unit = base_volume_unit;
        for(Map.Entry<String, Double> unit_mapper : volume_unit_library.entrySet())
            if(volume_unit.contains(unit_mapper.getKey())){
                unit = unit_mapper.getKey();
                value = volume_unit_library.get(unit) / volume_unit_library.get(base_volume_unit);
            }
        return checkInversion(volume_unit, unit, value);
    }

    /** Convert value if unit is -1 **/
    public static double checkInversion(String full_unit, String specific_unit, double value){
        if(full_unit.contains(specific_unit+"-1"))
            value = 1.0 / value;
        return value;
    }

    /** Set base units **/
    public static void setBaseLengthUnit(String length_unit){
        base_length_unit = length_unit;
    }
    public static void setBaseMassUnit(String mass_unit){
        base_mass_unit = mass_unit;
    }
    public static void setBaseTimeUnit(String time_unit){
        base_time_unit = time_unit;
    }
    public static void setBaseTemperatureUnit(String temperature_unit){
        base_temperature_unit = temperature_unit;
    }
    public static String getBaseLengthUnit(){ return base_length_unit; }
    public static String getBaseMassUnit(){ return base_mass_unit; }
    public static String getBaseTimeUnit(){ return base_time_unit; }
    public static String getBaseTemperatureUnit(){ return base_temperature_unit; }

    /** Load the default units into the unit convertor **/
    public static void loadDefault(){

        // set the base units
        base_length_unit = "um";
        base_mass_unit = "ug";
        base_time_unit = "second";

        // load the default length units
        length_unit_libary.put("m", 1e6);
        length_unit_libary.put("dm", 1e5);
        length_unit_libary.put("cm", 1e4);
        length_unit_libary.put("mm", 1e3);
        length_unit_libary.put("um", 1.0);
        length_unit_libary.put("µm", 1.0);
        length_unit_libary.put("nm", 1e-3);

        // load the default mass units
        mass_unit_libary.put("kg", 1e9);
        mass_unit_libary.put("g", 1e-6);
        mass_unit_libary.put("mg", 1e3);
        mass_unit_libary.put("ug", 1.0);
        mass_unit_libary.put("µg", 1.0);
        mass_unit_libary.put("fg", 1e-9);

        // load the default time units
        time_unit_libary.put("day", 86400.0);
        time_unit_libary.put("days", 86400.0);
        time_unit_libary.put("hour", 3600.0);
        time_unit_libary.put("hours", 3600.0);
        time_unit_libary.put("minute", 60.0);
        time_unit_libary.put("minutes", 60.0);
        time_unit_libary.put("second", 1.0);
        time_unit_libary.put("seconds", 1.0);
        time_unit_libary.put("s", 1.0);
        time_unit_libary.put("millisecond", 1e-3);
        time_unit_libary.put("milliseconds", 1e-3);
        time_unit_libary.put("ms", 1e-3);
        time_unit_libary.put("microsecond", 1e-6);
        time_unit_libary.put("microseconds", 1e-6);
        time_unit_libary.put("us", 1e-6);
        time_unit_libary.put("µs", 1e-6);
        time_unit_libary.put("nanosecond", 1e-9);
        time_unit_libary.put("nanoseconds", 1e-9);
        time_unit_libary.put("ns", 1e-9);
        time_unit_libary.put("picosecond", 1e-12);
        time_unit_libary.put("picoseconds", 1e-12);
        time_unit_libary.put("ps", 1e-12);
        time_unit_libary.put("femtosecond", 1e-15);
        time_unit_libary.put("femtoseconds", 1e-15);
        time_unit_libary.put("fs", 1e-15);

        // load the default volumeunits
        mass_unit_libary.put("L", 1.0e3);
        mass_unit_libary.put("mL", 1.0);
        mass_unit_libary.put("uL", 1.0e-3);
        mass_unit_libary.put("µL", 1.0e-3);
        mass_unit_libary.put("nL", 1.0e-6);
    }

    /** Main function for testing **/
    public static void main(String[] args){

        // create test value and unit
        double value = 5;
        String unit = "m-1";

        // run test
        System.out.println("UnitsOld.main()");
        System.out.println("default length = um");
        System.out.println("input: " + value + unit);
        System.out.println("output: " + value * convertLength(unit));
    }
}
