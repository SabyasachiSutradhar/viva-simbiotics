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
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;

import java.util.HashMap;

/**
 * Created by jonny on 12/07/15.
 */
public class SubstanceSheppardField extends Device {

    double limit_x;
    double limit_z;
    double res_x = 5;
    double res_z = 5;
    double y_plane = 0;

    /** Constructors and copy**/
    public SubstanceSheppardField(){
        super();
    }
    public SubstanceSheppardField getCopy(){
        SubstanceSheppardField device = new SubstanceSheppardField();
        device.y_plane = y_plane;
        device.limit_x = limit_x;
        device.limit_z = limit_z;
        device.res_x = res_x;
        device.res_z = res_z;
        return device;
    }

    /** Initialise the substance sampler **/
    public void init(Model model){
        limit_x = World.getInstance().getMaxBounds()[0];
        limit_z = World.getInstance().getMaxBounds()[2];
    }

    /** Run and get map **/
    //public double[][] automate(String chemical_id){
    public HashMap<double[], Double> automate(String substance_id){

        //double[][] result = new double[(int)(limit_x / res_x) * 2][(int)(limit_z / res_z) * 2];
        HashMap<double[], Double> result = new HashMap<>();

        for(int i = 0; i < (limit_x / res_x) * 2; i++){
            for(int j = 0; j < (limit_z / res_x) * 2; j++){
                double[] position = new double[]{(i * res_x) - limit_x + 1, y_plane, (j * res_z) - limit_z + 1};
                System.out.println(Exporter.formatDoubleArray(position));
                //result[i][j] = World.getInstance().getExtracellularConcentration(chemical_id, position);
                result.put(position, World.getInstance().getExtracellularConcentration(substance_id, position));
            }
        }

        return result;
    }
}
