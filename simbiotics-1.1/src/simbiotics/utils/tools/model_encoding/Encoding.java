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

package simbiotics.utils.tools.model_encoding;

import simbiotics.plugs.interfaces.iEncoding;

import java.util.HashMap;

/**
 * Created by jonny on 10/06/16.
 */
public class Encoding implements iEncoding {

    private HashMap<String, Object> data_map = new HashMap<String, Object>();

    public <T> T getData(String key){
        return (T) data_map.get(key);
    }

    public HashMap<String, Object> getAllData(){
        return data_map;
    }

    public <T> void addData(String key, T data){
        data_map.put(key, data);
    }

    public void removeData(String key){
        data_map.remove(key);
    }

    public boolean containsKey(String key){
        return data_map.containsKey(key);
    }

    public boolean containsValue(Object value){
        return data_map.containsValue(value);
    }

    public void setData(HashMap<String, Object> data_map){
        this.data_map = new HashMap((HashMap<String, Object>)data_map.clone());
    }


    public void setData(iEncoding encoding){
        setData(encoding.getAllData());
    }
}
