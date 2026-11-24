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

package simbiotics.library.devices.measure;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 14/07/15.
 */
public class BondDetector {

    /*********************************************************************/

    public static volatile double bonds_formed;
    public static volatile double bonds_broken;
    public static volatile double bonds_current;
    private static double last_formed = 0;
    private static double last_broken = 0;
    private static double last_current = 0;

    ///////////////////////////////////////////////////////////////////////

    public static double num_of_cells;
    public static double num_of_unbonded;
    public static double num_of_bonded;
    public static double last_num_of_cells;
    public static double last_num_of_unbonded;
    public static double last_num_of_bonded;
    public static double last_num_of_sessile;
    public static double last_num_of_nonsessile;

    public static double num_of_sessile;
    public static double num_of_nonsessile;

    public static double num_of_bonds;

    public static HashMap<Integer, Integer> aggregate_sizes = new HashMap<>();

    /*********************************************************************/

    public static synchronized void bondFormed(){
        bonds_formed++;
        bonds_current++;
    }
    public static synchronized void bondBroken(){
        bonds_broken += 1;
        bonds_current -= 1;
    }

    ///////////////////////////////////////////////////////////////////////

    public static void count(ArrayList<iAgent> cells){
        num_of_cells = cells.size();
        num_of_unbonded = 0;
        num_of_bonded = 0;
        num_of_nonsessile = 0;
        num_of_sessile = 0;
        num_of_bonds = 0;
        aggregate_sizes = new HashMap<>();

        for(iAgent cell : cells)
            characteriseCell(cell);
    }

    public static void characteriseCell(iAgent cell){

        iState state = cell.getState("SESSILE");
        if(state != null){
            if(state.isActive()){
                num_of_sessile++;
            }else{
                num_of_nonsessile++;
            }
        }

        int bonds = cell.getBody().getPhysicalBonds().size();
        num_of_bonds += bonds;
        registerBonds(bonds);

        if(bonds > 0)
            num_of_bonded++;
        else
            num_of_unbonded++;

    }

    public static void registerBonds(int bonds){
        int previous = 0;

        if(aggregate_sizes.containsKey(bonds))
            previous = aggregate_sizes.get(bonds);

        aggregate_sizes.put(
                bonds,
                previous + 1
        );
    }

    /*********************************************************************/

    public static void step(){
        last_current = bonds_current;
        last_formed = bonds_formed;
        last_broken = bonds_broken;
        last_num_of_cells = num_of_cells;
        last_num_of_unbonded = num_of_unbonded;
        last_num_of_bonded = num_of_bonded;
        last_num_of_sessile = num_of_sessile;
        last_num_of_nonsessile = num_of_nonsessile;
    }

    /*********************************************************************/

    public static double getDeltaCurrent(){
        return bonds_current - last_current;
    }
    public static double getDeltaFormed(){
        return bonds_formed - last_formed;
    }
    public static double getDeltaBroken(){
        return bonds_broken - last_broken;
    }
    public static double getDeltaSessile(){
        return num_of_sessile - last_num_of_sessile;
    }
    public static double getDeltaNonsessile(){
        return num_of_nonsessile - last_num_of_nonsessile;
    }
    public static double getDeltaCells(){
        return num_of_cells - last_num_of_cells;
    }
    public static double getDeltaUnbonded(){
        return num_of_unbonded - last_num_of_unbonded;
    }
    public static double getDeltaBonded(){
        return num_of_bonded - last_num_of_bonded;
    }
    public static double getAverageBondsPerBondedCell(){
        return bonds_current / num_of_bonded;
    }
    public static double getAverageBondsPerCell(){
        return bonds_current / num_of_cells;
    }
    public static double getAverageBondsPerSessileCell(){
        return bonds_current / num_of_sessile;
    }
    public static double calculateK(){
        if(num_of_unbonded == 0) return num_of_bonds;
        return (num_of_bonds / Math.pow(num_of_unbonded, 2));
    }
    /*********************************************************************/
}
