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

package simbiotics.library.devices.chemicals;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Device;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import cx3dp.utilities.Matrix;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 12/07/15.
 */
public class SubstanceSheppardFieldFromSource extends Device {

    Axis axis_a;
    Axis axis_b;
    double limit_a;
    double limit_b;
    double res_a = 1;
    double res_b = 1;
    double[] source_position;

    /** Constructors and copy**/
    public SubstanceSheppardFieldFromSource(){
        super();
        axis_a = Axis.X;
        axis_b = Axis.Z;
        res_a = 1;
        res_b = 1;
    }
    public SubstanceSheppardFieldFromSource(double[] source_position){
        this();
        this.source_position = source_position;
    }
    public SubstanceSheppardFieldFromSource(String source_id){
        this();
        this.source_position = World.getInstance().getChemicalInterface(source_id).getPosition();
    }
    public SubstanceSheppardFieldFromSource(String source_id, Axis axis_a, double res_a, Axis axis_b, double res_b){
        super();
        this.source_position = World.getInstance().getChemicalInterface(source_id).getPosition();
        this.axis_a = axis_a;
        this.res_a = res_a;
        this.axis_b = axis_b;
        this.res_b = res_b;
    }
    public SubstanceSheppardFieldFromSource(double[] source_position, Axis axis_a, double res_a, Axis axis_b, double res_b){
        super();
        this.source_position = source_position;
        this.axis_a = axis_a;
        this.res_a = res_a;
        this.axis_b = axis_b;
        this.res_b = res_b;
    }
    public SubstanceSheppardFieldFromSource getCopy(){
        return new SubstanceSheppardFieldFromSource(source_position, axis_a, res_a, axis_b, res_b);
    }

    /**
     * Initialise the sample limits (the world axis max)
     *
     * @param model The model in which the device exists
     */
    public void init(Model model){
        limit_a = World.getInstance().getMaxBounds()[axis_a.ordinal()];
        limit_b = World.getInstance().getMaxBounds()[axis_b.ordinal()];
    }

    /**
     * Get the result map of (distance -> list<concentration>) for the given substance id
     *
     * @param substance_id      The substance id to be mapped
     * @return                  The map of (distance -> list<concentration>)
     */
    public HashMap<Double, ArrayList<Double>> automate(String substance_id){
        HashMap<Double, ArrayList<Double>> result = new HashMap<>();

        // loop through all axis a and axis b points (divide world size [limit_axis*2] / axis_resolution)
        for(int i = 0; i < (limit_a / res_a) * 2; i++){
            for(int j = 0; j < (limit_b / res_b) * 2; j++){

                // initialise the new position to be the source position (so that it's planar coordinate is equal to the source's)
                double[] position = source_position.clone();

                // update the positions axis a and axis b coordinates (axis loop index * axis resolution) (+1 as diffusion nodes don't count negative edge)
                position[axis_a.ordinal()] = (i * res_a) - limit_a + 1;
                position[axis_b.ordinal()] = (j * res_b) - limit_b + 1;

                // calculate the distance this position is from the source
                double distance = Matrix.norm(Matrix.subtract(position, source_position));

                // calculate the concentration at the given position
                double concentration = World.getInstance().getExtracellularSheppardConcentration(substance_id, position);

                // store the result [distance -> list<concentration>]
                if(!result.containsKey(distance))
                    result.put(distance, new ArrayList<Double>());
                result.get(distance).add(concentration);
            }
        }
        return result;
    }
}
