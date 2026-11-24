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

package simbiotics.library.exporters.sampler.samples;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.Sample;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;

import java.util.ArrayList;
import java.util.Map;

/**
 * Created by jonny on 26/01/17.
 */

public class TotalVelocity extends Sample {

    public String cell_name = "";
    private String id = "velocity";

    public TotalVelocity(){}
    public TotalVelocity(String cell_name){
        this.cell_name = cell_name;
        id += "_"+cell_name;
    }

    public double takeSample(){
      //  double total_velocity = 0;
        double[] total_velocity2 = new double[3];

        int n = 0;
        ArrayList<iAgent> cells = new ArrayList(World.getInstance().getCellList());
        for(iAgent cell : cells){
           // if(!cell_name.equals("")){
             //   for(Map.Entry<String, iAgent> named_cell_entry : World.getInstance().tracked_cells.entrySet())
              //      if(named_cell_entry.getKey().equals(cell_name))
               //         return Matrix.norm(named_cell_entry.getValue().getGeometry().getVelocity());
            //}else{
                //total_velocity += Matrix.norm(cell.getBody().getVelocity());
                total_velocity2 = Matrix.add(total_velocity2, cell.getBody().getVelocity());
            //}

        }

        return Matrix.norm(total_velocity2);
        //return total_velocity;

    }

    public String getID(){
        return id;
    }
}