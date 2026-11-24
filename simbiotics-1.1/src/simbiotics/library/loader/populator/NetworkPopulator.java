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
import simbiotics.utils.json.JSONArray;
import simbiotics.utils.json.JSONObject;
import simbiotics.library.structures.NetworkData;

/**
 * Created by jonny on 11/03/17.
 */
public class NetworkPopulator implements iPopulator {

    public void populate(JSONObject model_data){
        JSONArray networks_array = null;
        try{
            networks_array = model_data.getJSONArray("networks");
        }catch(Exception e){
            System.out.println("ModelParser: No networks defined in model");
        }
        if(networks_array != null){
            for(int i = 0; i < networks_array.length(); i++){
                JSONObject network_data = networks_array.getJSONObject(i);
                NetworkData network = new NetworkData();
                network.parseJSONParameters(network_data);

                ModelData.networks.put(network_data.getString("network_id"), network);
                ModelData.modules_id_map.put(network_data.getString("network_id"), network_data.getString("module_id"));
            }
        }
    }
    @Override
    public void load(String key, Object value, String target_id, String target_type){

    }
}
