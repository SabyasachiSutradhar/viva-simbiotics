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
import simbiotics.utils.logic.network.Transitions;

/**
 * Created by jonny on 11/03/17.
 */
public class TransitionPopulator implements iPopulator {

    public void populate(JSONObject model_data){
        JSONArray all_transitions_data = null;
        try{
            all_transitions_data = model_data.getJSONArray("transitions");
        }catch(Exception e){
            System.out.println("ModelParser: No transitions defined in model");
        }
        if(all_transitions_data != null){
            for(int i = 0; i < all_transitions_data.length(); i++){
                JSONObject transitions_data = all_transitions_data.getJSONObject(i);
                String transitions_id = transitions_data.getString("transitions_id");
                Transitions transitions = new Transitions();
                transitions.setTransitionsId(transitions_id);

                JSONArray transitions_array = null;
                try{
                    transitions_array = transitions_data.getJSONArray("transitions");
                }catch(Exception e){
                    System.out.println("ModelParser: No transitions defined for state group ["+transitions_id+"]");
                }
                if(transitions_array != null){
                    for(int j = 0; j < transitions_array.length(); j++){
                        JSONObject transition = transitions_array.getJSONObject(j);
                        transitions.add(transition.getString("state_a"), transition.getString("transition"), transition.getString("state_b"));
                    }
                    ModelData.transitions.put(transitions_id, transitions);
                }
            }
        }

    }

    @Override
    public void load(String key, Object value, String target_id, String target_type){

    }
}
