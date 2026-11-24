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

/**
 * Created by jonny on 11/03/17.
 */
public class BindingSitePopulator implements iPopulator {

    public void load(JSONObject model_data){
        JSONArray binding_sites_array = null;
        try{
            binding_sites_array = model_data.getJSONArray("binding_sites");
        }catch(Exception e){
            System.out.println("ModelParser: No binding sites defined in model");
        }
        if(binding_sites_array != null){
            for(int i = 0; i < binding_sites_array.length(); i++){
                JSONObject binding_site = binding_sites_array.getJSONObject(i);
                ModelData.binding_sites.add(binding_site.getString("binding_site_id"));
            }
        }
    }

    @Override
    public void load(String key, Object value, String target_id, String target_type){

    }
}
