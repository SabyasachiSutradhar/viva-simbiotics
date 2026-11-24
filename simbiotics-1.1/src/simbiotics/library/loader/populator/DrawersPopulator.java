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
import simbiotics.plugs.interfaces.iPopulator;
import simbiotics.visualisation.graphics.drawers.Drawer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 11/03/17.
 */
public class DrawersPopulator implements iPopulator {

    @Override
    public void load(String key, Object value, String target_id, String target_type){
        if(!(value instanceof ArrayList))
            return;
        ArrayList constants = (ArrayList) value;

        for(Object constant : constants){
            HashMap<String, String> the_dimension = (HashMap) constant;
            int n = 0;
            String exporter_id = null;
            ArrayList species_data = null;
            for(Map.Entry dimension_entry : the_dimension.entrySet()){
                n++;
                if(dimension_entry.getKey().equals("id"))
                    exporter_id = (String) dimension_entry.getValue();
                else
                    species_data = (ArrayList) dimension_entry.getValue();
                if(n % 2 == 0){

                    String the_drawer_type = "";
                    String the_drawer_id = "";
                    for(Object entry : species_data){
                        HashMap<String, Object> entry_map = (HashMap) entry;
                        String tmp_id = null;
                        Object tmp_data = null;
                        for(Map.Entry<String, Object> inner_entry : entry_map.entrySet()){
                            n++;
                            if(inner_entry.getKey().equals("id"))
                                tmp_id = (String) inner_entry.getValue();
                            else
                                tmp_data = inner_entry.getValue();
                            if(n % 2 == 0){
                                if(tmp_id.equals("drawer_type"))
                                    the_drawer_type = String.valueOf(tmp_data);

                                if(tmp_id.equals("drawer_id"))
                                    the_drawer_id = String.valueOf(tmp_data);
                            }
                        }
                    }
                    Drawer new_drawer = Library.getDrawer(the_drawer_type);
                    try{
                        JSONPipe.loadJSONData(species_data, new_drawer);
                    }catch(Exception e){
                        e.printStackTrace();
                    }
                    new_drawer.setDrawerId(the_drawer_id);
                    ModelData.drawers.put(the_drawer_id, new_drawer);
                }
            }
        }
    }
}
