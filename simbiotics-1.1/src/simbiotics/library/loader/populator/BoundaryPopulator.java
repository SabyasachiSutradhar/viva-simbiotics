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

import simbiotics.utils.json.JSONPipe;
import simbiotics.core.engine.Library;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.core.model.ModelData;
import simbiotics.plugs.interfaces.iPopulator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 11/03/17.
 */
public class BoundaryPopulator implements iPopulator {

    @Override
    public void load(String key, Object value, String target_id, String target_type){
        if(!(value instanceof ArrayList))
            return;
        ArrayList constants = (ArrayList) value;

        for(Object constant : constants){
            HashMap<String, String> the_dimension = (HashMap) constant;
            int n = 0;
            String species_id = null;
            ArrayList species_data = null;
            for(Map.Entry dimension_entry : the_dimension.entrySet()){
                n++;
                if(dimension_entry.getKey().equals("id"))
                    species_id = (String) dimension_entry.getValue();
                else
                    species_data = (ArrayList) dimension_entry.getValue();
                if(n % 2 == 0)
                    buffer(species_id, species_data);
            }
        }
    }

    public void buffer(String boundary_id, ArrayList boundary_data){
        String[] tokens = boundary_id.split("_");
        String the_boundary_type = tokens[0];
        BoundaryCondition boundary_condition = Library.getBoundary(the_boundary_type).getCopy();
        try{
            JSONPipe.loadJSONData(boundary_data, boundary_condition);
            ModelData.boundary_map.put(boundary_id, boundary_condition);
        }catch(Exception e){
            e.printStackTrace();
        }
    }

}
