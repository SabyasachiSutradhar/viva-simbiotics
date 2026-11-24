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

/**
 * Created by jonny on 12/07/15.
 */
public class ChemicalFeld2DImager extends Device {

    Axis axis_a;
    Axis axis_b;
    double limit_a;
    double limit_b;
    double res_a;
    double res_b;
    double plane;

    /** Constructors and copy**/
    public ChemicalFeld2DImager(){
        super();
        axis_a = Axis.X;
        axis_b = Axis.Z;
        res_a = 1;
        res_b = 1;
        plane = 0;
    }
    public ChemicalFeld2DImager(Axis axis_a, double res_a, Axis axis_b, double res_b, double plane){
        super();
        this.axis_a = axis_a;
        this.res_a = res_a;
        this.axis_b = axis_b;
        this.res_b = res_b;
        this.plane = plane;
    }
    public ChemicalFeld2DImager getCopy(){
        return new ChemicalFeld2DImager(axis_a, res_a, axis_b, res_b, plane);
    }

    /** Initialise the substance sampler **/
    public void init(Model model){
        limit_a = World.getInstance().getMaxBounds()[axis_a.ordinal()];
        limit_b = World.getInstance().getMaxBounds()[axis_b.ordinal()];
    }

    /** Run and get map **/
    public double[][] automate(String chemical_id){

        double[][] result = new double[(int)(limit_a / res_a) * 2][(int)(limit_b / res_b) * 2];

        for(int i = 0; i < (limit_a / res_a) * 2; i++){
            for(int j = 0; j < (limit_b / res_a) * 2; j++){
                double[] position = new double[]{plane, plane, plane};
                position[axis_a.ordinal()] = (i * res_a) - limit_a + 1;
                position[axis_b.ordinal()] = (j * res_b) - limit_b + 1;
                result[i][j] = World.getInstance().getExtracellularSheppardConcentration(chemical_id, position);
            }
        }

        return result;
    }
}
