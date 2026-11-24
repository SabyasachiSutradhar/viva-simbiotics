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

package simbiotics.core.engine;

import cx3dp.utilities.HashT;

/**
 * Created by jonny on 28/10/15.
 */
public class Constants {

    public static double
            TIME_STEP;


    /** List of constants **/
    public static HashT<String, Double> constants = new HashT<String, Double>();

    /** Load default constants **/
    public static void loadDefault(){
        defineConstant("TIME_STEP", 0.01);
        defineConstant("COLLISION_ELASTICITY", 1.0);
        defineConstant("SPRING_OFFSET", 0.1);
        defineConstant("SPRING_EXTENSION", 0.5);
        defineConstant("DIVISION_OFFSET", 0.1);
        defineConstant("PIXELS_PER_MICRON", 1.0);
        defineConstant("COLLISION_SPRING_CONSTANT", 75.0);
        defineConstant("INTERNAL_SPRING_CONSTANT", 200.0);
        defineConstant("EPS_TO_CELL_SPRING_CONSTANT", 20.0);
        defineConstant("EPS_TO_EPS_SPRING_CONSTANT", 25.0);
        defineConstant("ADHESION_SPRING_CONSTANT", 0.1);
        defineConstant("NON_SPECIFIC_SCALE_CONSTANT", 5.0);
        defineConstant("NON_SPECIFIC_SPRING_CONSTANT", 1.0);
        defineConstant("DEFAULT_RANGE_FACTOR", 2.0);
        defineConstant("DEFAULT_THRESHOLD_FACTOR", 1.2);
        defineConstant("FLAGELLAR_FORCE_CONSTANT", 5.0);
        defineConstant("SURFACE_BOND_CONSTANT", 20.0);
        defineConstant("P_END_RUN", 0.25);
        defineConstant("P_END_TUMBLE", 0.35);
        defineConstant("P_CONJUGATION", 0.5);
        defineConstant("BOND_CELL_SPRING_CONSTANT", 30.0);
        defineConstant("BOND_CELL_LENGTH_RESTING", 20.0);
        defineConstant("BOND_CELL_LENGTH_BREAKING", 100.0);
        defineConstant("BOND_SURFACE_SPRING_CONSTANT", 10.0);
        defineConstant("BOND_SURFACE_LENGTH_RESTING", 16.0);
        defineConstant("BOND_SURFACE_LENGTH_BREAKING", 100.0);
        defineConstant("SPHERE_DEFAULT_DIAMETER", 1.0);
        defineConstant("SPHERE_DEFAULT_MASS", 1.0);
        defineConstant("EPS_DEFAULT_DIAMETER", 1.0);
        defineConstant("SOLUTE_DEFAULT_DIAMETER", 0.5);
        defineConstant("GROWTH_RATE", 25.0);
        defineConstant("DEFAULT_GROWTH_DEVIATION", 0.2);
        defineConstant("INITIAL_VOLUME_VARIATION", 0.2);
        defineConstant("DEFAULT_INTERACTION_RATE", 50.0);
        defineConstant("SPACE_BETWEEN_CELLS", 1.0);
        defineConstant("SPAWN_BOUNDARY_MARGIN", 1.0);
    }

    /** Define a new constant **/
    public static void defineConstant(String constant_id, Double value){
        constants.put(constant_id, value);
    }

    /** Get the value of a given constant **/
    public static Double get(String constant_id){
        return constants.get(constant_id);
    }

    /** Get the map of constants **/
    public static HashT<String, Double> getConstants(){
        return constants;
    }
}
