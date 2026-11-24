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
import simbiotics.core.model.ModelData;
import simbiotics.plugs.interfaces.iSurfaceProperty;
import simbiotics.plugs.interfaces.iPopulator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 11/03/17.
 */
public class SurfacePropetyPopulator implements iPopulator {

    @Override
    public void load(String key, Object value, String id, String type){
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
        iSurfaceProperty boundary_condition = Library.getSurfaceProperty(the_boundary_type).getCopy();
        try{

            String the_boundary_id = resolveBoundaryID(boundary_data);
            if(the_boundary_id == null)
                the_boundary_id = boundary_id;
            JSONPipe.loadJSONData(boundary_data, boundary_condition);
            ModelData.surface_properties.put(the_boundary_id, boundary_condition);
        }catch(Exception e){
            e.printStackTrace();
        }
    }

    public String resolveBoundaryID(ArrayList boundary_data){
        for(Object data : boundary_data){
            HashMap data_map = (HashMap) data;
            if(data_map.get("id").equals("property_id"))
                return String.valueOf(data_map.get("data"));
        }
        return null;
    }
}
