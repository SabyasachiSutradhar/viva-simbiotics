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

package simbiotics.library.loader.populator;

import simbiotics.core.model.ModelData;
import simbiotics.plugs.interfaces.iPopulator;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 11/03/17.
 */
public class WorldPopulator implements iPopulator {


    HashMap<String, Double> dimensions;

    @Override
    public void load(String key, Object value, String target_id, String target_type){
        if(!(value instanceof ArrayList))
            return;
        ArrayList dimensions = (ArrayList)value;

        for(Object dimension: dimensions){
            HashMap the_world = (HashMap) dimension;

            String world_type = String.valueOf(the_world.get("id"));

            ArrayList world_dimensions = (ArrayList) the_world.get("data");

            double[] the_dimensions = new double[3];
            for(int i = 0; i < world_dimensions.size(); i++){
                HashMap dimension_data = (HashMap) world_dimensions.get(i);
                the_dimensions[i] = Double.valueOf(String.valueOf(dimension_data.get("data")));
            }
            if(world_type.equals("2D_world")){
                ModelData.systems_map.put("physics", "standard_2d");
                ModelData.setWorld(the_dimensions[0], 1, the_dimensions[1]);
            }else{
                ModelData.systems_map.put("physics", "standard");
                ModelData.setWorld(the_dimensions);
            }
        }
    }

    public void processDimension(String dimension_id, double dimension_value){
        if(dimensions == null)
            dimensions = new HashMap<>();
        dimensions.put(dimension_id, dimension_value);
    }

    public void buffer(){
        ModelData.setWorld(dimensions.get("world_x"), dimensions.get("world_y"), dimensions.get("world_z"));
    }
}
