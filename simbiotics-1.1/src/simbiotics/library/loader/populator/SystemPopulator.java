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
import java.util.Map;

/**
 * Created by jonny on 11/03/17.
 */
public class SystemPopulator implements iPopulator {


    @Override
    public void load(String key, Object value, String target_id, String target_type){
        if(!(value instanceof ArrayList))
            return;
        ArrayList constants = (ArrayList)value;

        for(Object constant: constants){
            HashMap<String, String> the_dimension = (HashMap)constant;
;
            int n = 0;
            String dimension_id = null;
            String dimension_value = null;
            for(Map.Entry dimension_entry : the_dimension.entrySet()){
                n++;
                if(dimension_entry.getKey().equals("id"))
                    dimension_id = (String)dimension_entry.getValue();
                else
                    dimension_value = (String)dimension_entry.getValue();

            }
           ModelData.systems_map.put(dimension_id, dimension_value);
        }
    }
}
