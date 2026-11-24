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
import simbiotics.utils.tools.model_encoding.CellEncoding;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 11/03/17.
 */
public class SpeciesPopulator implements iPopulator {

    private String species_id;

    @Override
    public void load(String key, Object value, String target_id, String target_type){
        if(!(value instanceof ArrayList))
            return;
        ArrayList constants = (ArrayList) value;

        for(Object constant : constants){
            HashMap<String, String> the_dimension = (HashMap) constant;
            int n = 0;
            String species_name = null;
            ArrayList species_data = null;
            for(Map.Entry dimension_entry : the_dimension.entrySet()){
                n++;
                if(dimension_entry.getKey().equals("id"))
                    species_name = (String) dimension_entry.getValue();
                else
                    species_data = (ArrayList) dimension_entry.getValue();
                if(n % 2 == 0)
                    buffer(species_name, species_data);
            }
        }
    }


    public void buffer(String species_name, ArrayList species_data){

        CellEncoding cell_encoding = new CellEncoding();
        cell_encoding.addData("species_name", species_name);

        for(Object data_entry : species_data){
            HashMap<String, Object> data_map = (HashMap) data_entry;
            int n = 0;
            String data_id = null;
            Object data_value = null;
            for(Map.Entry<String, Object> data_obj : data_map.entrySet()){
                n++;
                if(data_obj.getKey().equals("id"))
                    data_id = (String) data_obj.getValue();
                else
                    data_value = data_obj.getValue();
                if(n % 2 == 0)
                    bufferData(cell_encoding, data_id, data_value);
            }
        }

        ModelData.species_list.add(species_id);
        ModelData.species_encodings.put(species_id, cell_encoding);

    }

    public void bufferData(CellEncoding encoding, String data_id, Object data_value){

        encoding.addData(data_id, data_value);
        species_id = encoding.getData("species_id");

        if(data_id.equals("species_id")){
            species_id = (String) data_value;
        }

        if(data_id.equals("morphology_id")){
            ModelData.species_morphologies.put(
                    species_id,
                    (String) data_value
            );
        }

        if(data_id.equals("the_behaviours")){
            ArrayList species_modules = new ArrayList();
            ArrayList all_modules = (ArrayList) data_value;


            for(Object module : all_modules){
                HashMap module_obj = (HashMap) module;

                String the_module_id = (String) module_obj.get("id");
                species_modules.add(the_module_id);
            }

            String[] module_array = new String[species_modules.size()];
            for(int i = 0; i < module_array.length; i++)
                module_array[i] = (String) species_modules.get(i);

            ModelData.species_modules.put(species_id, module_array);
        }

        if(data_id.equals("the_states")){
            ArrayList species_modules = new ArrayList();
            ArrayList all_modules = (ArrayList) data_value;


            for(Object module : all_modules){
                HashMap module_obj = (HashMap) module;

                String the_module_id = (String) module_obj.get("id");
                species_modules.add(the_module_id);
            }

            String[] module_array = new String[species_modules.size()];
            for(int i = 0; i < module_array.length; i++)
                module_array[i] = (String) species_modules.get(i);

            ModelData.species_states.put(species_id, module_array);
        }

        if(data_id.equals("the_links")){
            ArrayList species_modules = new ArrayList();
            ArrayList all_modules = (ArrayList) data_value;


            for(Object module : all_modules){
                HashMap module_obj = (HashMap) module;

                String the_module_id = (String) module_obj.get("id");
                species_modules.add(the_module_id);
            }

            String[] module_array = new String[species_modules.size()];
            for(int i = 0; i < module_array.length; i++)
                module_array[i] = (String) species_modules.get(i);

            ModelData.species_links.put(species_id, module_array);
        }

        if(data_id.equals("colour")){
            ArrayList species_modules = new ArrayList();
            ArrayList all_modules = (ArrayList) data_value;


            int[] rgba = new int[4];
            int n = 0;
            for(Object module : all_modules){
                HashMap module_obj = (HashMap) module;

                int value = Integer.valueOf(String.valueOf(module_obj.get("data")));
                rgba[n++] = Integer.valueOf(value);
            }

            Color color = new Color(rgba[0], rgba[1], rgba[2], rgba[3]);
            ModelData.species_colours.put(species_id, color);
        }

    }
}
