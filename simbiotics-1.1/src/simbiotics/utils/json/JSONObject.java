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

package simbiotics.utils.json;

/**
 * Created by jonny on 14/05/17.
 */
public class JSONObject {

    public JSONObject(){

    }

    public JSONObject(String file){

    }

    public int getInt(String id){
        return 0;
    }

    public String getString(String id){
        return "";
    }

    public boolean has(String id){
        return true;
    }

    public JSONArray getJSONArray(String id){
        return new JSONArray();
    }

    public double getDouble(String id){
        return 0;
    }

    public boolean getBoolean(String id){
        return true;
    }

    public String[] keySet(){
        return new String[0];
    }

    public String get(String key){
        return null;
    }

    public JSONObject getJSONObject(String center_point){
        return null;
    }

    public void put(String aggregates, Object json_array){

    }
}
