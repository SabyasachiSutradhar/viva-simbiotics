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

package simbiotics.core.boundaries;

import simbiotics.plugs.interfaces.iSurfaceProperty;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.utils.tools.Cloner;
import simbiotics.library.structures.Pair;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 22/02/16.
 */
public class BoundaryData implements iSurfaceProperty, Serializable {

    @DomainBinding(target="surface_properties")
    public String property_id = "";

    @TypeBinding(type="surface_properties")
    public String property_type = "";

    // boundary properties
    protected HashMap<String, Object> properties = new HashMap<>();

    /** Constructors and copy **/
    public BoundaryData(){}
    public BoundaryData(HashMap<String, Object> properties){
        this.properties = properties;
    }
    public BoundaryData(Pair<String, ? extends Object>... properties){
        this.properties = new HashMap<>();
        for(Pair<String, ? extends Object> property : properties)
            this.properties.put(property.getKey(), property.getValue());
    }

    public BoundaryData getCopy(){
        BoundaryData boundary_information = new BoundaryData();
        boundary_information.property_id = property_id;
        boundary_information.property_type = property_type;

        if(properties != null)
            for(Map.Entry<String, Object> property : properties.entrySet())
                boundary_information.addProperty(property.getKey(), Cloner.clone(property.getValue()));


        return boundary_information;
    }

    /** Add/remove properties **/
    public void addProperty(String property_id, Object property){
        if(properties == null)
            properties = new HashMap<>();
        properties.put(property_id, property);
    }
    public Object getProperty(String property_id){
        return properties.get(property_id);
    }
    public <T> T getPropertyCasted(String property_id){
        return (T)properties.get(property_id);
    }

    public String getPropertyId(){
        return property_id;
    }

    public void setPropertyId(String property_id){
        this.property_id = property_id;
    }
    public HashMap<String, Object> getAllProperties(){
        return properties;
    }
    public String getPropertyType(){
        return property_type;
    }
}
