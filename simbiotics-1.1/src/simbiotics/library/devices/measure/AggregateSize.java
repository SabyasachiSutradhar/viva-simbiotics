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

import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Agent;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.NonSpecific;

import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 */
public class AggregateSize {
    private static ArrayList<Integer> aggregates;
    private static ArrayList<Integer> non_specific_aggregates;


    /////////////////////////////////////////////////////////////
    ///////             Specific                       /////////
    /////////////////////////////////////////////////////////////

    /** Calculate the aggregate sizes of the world cell list **/
    public static void calculateAggregateSizes(){
        ArrayList<iAgent> cells = World.getInstance().getCellList();
        ArrayList<Integer> checked = new ArrayList<>();
        aggregates = new ArrayList<>();

        for(iAgent cell : cells){
            if(checked.contains(cell.getID()))
                continue;
            if(cell.getBody().getPhysicalBonds().size() == 0)
                continue;
            int aggregate_size = calculateAggregateSize(cell, checked);
            aggregates.add(aggregate_size);
        }
    }

    /** Recursively calculate the aggregate size for a specific cell - checked array contains ID's of cells which have been checked **/
    public static int calculateAggregateSize(iAgent cell, ArrayList<Integer> checked){

        // if this cell has already been checked, return 0 (this is summed up to give the total aggregate size)
        if(checked.contains(cell.getID()))
            return 0;

        // add this cell to the checked list
        checked.add(cell.getID());

        // set the aggregate size to be 1
        int aggregate_size = 1;

        // loop through all bond partners, recursively calculating the overall aggregate size
        ArrayList<PhysicalBond> bonds = cell.getBody().getPhysicalBonds();
        for(PhysicalBond bond : bonds){
            Agent agent = bond.getOppositeGeometry(cell.getGeometry()).getAgent();
            if(agent.getType().equals("cell"))
                aggregate_size += calculateAggregateSize((iAgent)bond.getOppositeGeometry(cell.getGeometry()).getAgent(), checked);
        }

        // aggregate sizes are solved recursively, thus the root call will have the summation of all these calculations - thus the total aggregate size
        return aggregate_size;
    }

    public static ArrayList<Integer> getAggregates(){
        return aggregates;
    }

    public static double getAverageAggregateSize(){
        double total = 0;
        for(int aggregate_size : aggregates)
            total += aggregate_size;
        if(aggregates.size() == 0)
            return 0;
        return total / aggregates.size();
    }


    /////////////////////////////////////////////////////////////
    ///////           NonSpecific                       /////////
    /////////////////////////////////////////////////////////////

    public static void calculateNonSpecificAggregateSizes(){
        ArrayList<iAgent> cells = World.getInstance().getCellList();
        ArrayList<Integer> checked = new ArrayList<>();
        non_specific_aggregates = new ArrayList<>();

        for(iAgent cell : cells){
            if(checked.contains(cell.getID()))
                continue;

            NonSpecific non_specific = cell.getCellModuleByKeyCasted("non_specific");
            if(non_specific == null)
                continue;
            ArrayList<Geometry> non_specific_interactions = non_specific.getInteractions();

            if(non_specific_interactions == null)
                continue;
            if(non_specific_interactions.size() == 0)
                continue;

            non_specific_aggregates.add(calculateNonSpecificAggregateSize(cell, non_specific_interactions, checked));
        }
    }

    public static int calculateNonSpecificAggregateSize(iAgent cell, ArrayList<Geometry> non_specific_interactions, ArrayList<Integer> checked){
        if(checked.contains(cell.getID()))
            return 0;
        checked.add(cell.getID());
        int aggregate_size = 1;

        for(Geometry geometry : non_specific_interactions){
            iAgent other_cell = (iAgent)geometry.getAgent();
            aggregate_size += calculateNonSpecificAggregateSize(other_cell, other_cell.<NonSpecific> getCellModuleByKeyCasted("non_specific").getInteractions(), checked);
        }
        return aggregate_size;
    }

    public static ArrayList<Integer> getNonSpecificAggregates(){
        return non_specific_aggregates;
    }

    public static double getAverageNonSpecificAggregateSize(){
        double total = 0;
        for(int aggregate_size : non_specific_aggregates)
            total += aggregate_size;
        if(non_specific_aggregates.size() == 0)
            return 0;
        return total / non_specific_aggregates.size();
    }

}
