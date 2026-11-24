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

import simbiotics.plugs.interfaces.iPopulator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 11/03/17.
 */
public abstract class Populator implements iPopulator {


    public void load(String key, Object value, String target_id, String target_type){
        if(!(value instanceof ArrayList))
            return;
        ArrayList constants = (ArrayList) value;

        for(Object constant : constants){
            HashMap<String, String> the_info = (HashMap) constant;
            int n = 0;
            String tmp = null;
            ArrayList the_data = null;
            for(Map.Entry the_entry : the_info.entrySet()){
                if(n++ % 2 == 0){
                    tmp = (String) the_entry.getValue();
                }else
                    the_data = (ArrayList) the_entry.getValue();
                if(n % 2 == 0){

                    String the_type = "";
                    String the_id = "";
                    for(Object entry : the_data){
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
                                if(tmp_id.equals(target_type))
                                    the_type = String.valueOf(tmp_data);

                                if(tmp_id.equals(target_id))
                                    the_id = String.valueOf(tmp_data);
                            }
                        }
                    }
                    try{
                        populate(the_id, the_type, the_data);
                    }catch(Exception e){
                        System.err.println("********");
                        System.err.println("Could not find Simbiotics definition for the module ["+the_id+"] which is of type ["+the_type+"]");
                        System.err.println("********");
                    }
                }
            }
        }
    }
    public abstract void populate(String id, String type, ArrayList species_data);
}
