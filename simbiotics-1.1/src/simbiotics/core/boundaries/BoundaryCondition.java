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

import simbiotics.core.model.World;
import simbiotics.library.properties.AdhesiveProperty;
import simbiotics.utils.json.JSONArray;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.io.Serializable;

/**
 * Created by jonny on 21/02/16.
 */
public abstract class BoundaryCondition implements iHaveMechanism, Serializable {

    // boundary axis
    public Axis axis = Axis.X;
    public AxisFace axis_face = AxisFace.MIN;

    // boundary min/max
    protected double position = 0.0;


    // boundary min/max properties
    protected BoundaryData property_object = new BoundaryData();
    public String property_id;

    public void resolveMechanism(){
        if(property_id != null)
            if(!property_id.equals("")){
                property_object = World.getInstance().getSurfacePropertyMap().get(property_id).getCopy();
                if(property_object instanceof AdhesiveProperty)
                    ((AdhesiveProperty)property_object).addPropertyStructure();
            }
    }

    /** Constructors and copy **/
    public BoundaryCondition(){
        MechanismResolver.add(this);
    }
    public BoundaryCondition(String property_id){
        this();
        this.property_id = property_id;
    }
    public BoundaryCondition(BoundaryData max_data){
        this();
        property_object = max_data;
    }
    public BoundaryCondition(double position){
        this();
        setPosition(position);
        property_object = new BoundaryData();
    }
    public BoundaryCondition(double position, AxisFace axis_face){
        this();
        setPosition(position);
        property_object = new BoundaryData();
        this.axis_face = axis_face;
    }
    public BoundaryCondition(double position, Axis axis, AxisFace axis_face){
        this();
        setPosition(position);
        property_object = new BoundaryData();
        this.axis_face = axis_face;
        this.axis = axis;
    }
    public abstract BoundaryCondition getCopy();
    public abstract String getID();

    /** Boundary interaction processing **/
    public double calculateVelocityFromBoundary(Geometry geometry, int axis){
        return geometry.getVelocity()[axis];
    }
    public double calculatePositionFromBoundary(Geometry geometry, int axis){
        return geometry.getTemporaryMassLocation()[axis];
    }
    public double wrap(double position){
        return position;
    }

    /** Boundary interaction (grab the boundary properties to pass to colliding geometry) **/
    public BoundaryData getPropertyObject(){
        return property_object == null ? null : property_object.getCopy();
    }

    public void setPropertyObject(BoundaryData property_object){
        this.property_object = property_object;
    }
    public double getPosition(){
        return position;
    }
    public void setPosition(double position){
        this.position = position;
    }
    public void setAxis(Axis axis){
        this.axis = axis;
    }
    public Axis getAxis(){
        return axis;
    }

    /** Parse simbiotics.utils.json data (importing/loading) **/
    public void parseJSONParameters(JSONObject module_data){
        setAxis(Axis.valueOf(module_data.getString("axis")));
        property_object = new BoundaryData();

        if(!module_data.has("properties"))
            return;

        JSONArray properties = module_data.getJSONArray("properties");
        for(int i = 0; i < properties.length(); i++){
            JSONObject property_data = properties.getJSONObject(i);
            this.property_object.addProperty(property_data.getString("property_id"), property_data.getString("value"));
        }

    }

    public void setAxisFace(AxisFace axis_face){
        this.axis_face = axis_face;
    }
    public AxisFace getAxisFace(){
        return axis_face;
    }

    public String getPropertyId(){
        return property_id;
    }
}
