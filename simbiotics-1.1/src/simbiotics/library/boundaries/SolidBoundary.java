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

package simbiotics.library.boundaries;

import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

/**
 * Created by jonny on 21/02/16.
 */
public class SolidBoundary extends BoundaryCondition {
    /**
     * Constructors and copy
     **/
    public SolidBoundary(){
        super();
        property_id = "";
    }

    public SolidBoundary(AxisFace axis_face){
        super();
        setAxisFace(axis_face);
        property_id = "";
    }
    public SolidBoundary(Axis axis, AxisFace axis_face){
        super();
        setAxis(axis);
        setAxisFace(axis_face);
        property_id = "";
    }
    public SolidBoundary(BoundaryData properties){
        super(properties);
    }
    public SolidBoundary(String property_id){
        super(property_id);
    }

    public SolidBoundary(double position){
        super(position);
    }

    public SolidBoundary(double position, AxisFace axis_face){
        super(position, axis_face);
    }
    public SolidBoundary(double position, Axis axis, AxisFace axis_face){
        super(position, axis, axis_face);
    }

    public BoundaryCondition getCopy(){
        SolidBoundary solid_boundary = new SolidBoundary(position, axis, axis_face);
        solid_boundary.setPropertyObject(getPropertyObject() == null ? null : getPropertyObject().getCopy());
        solid_boundary.property_id = property_id;
        return solid_boundary;
    }

    @Override
    public double calculateVelocityFromBoundary(Geometry geometry, int axis){
        double cell_position = geometry.getTemporaryMassLocation()[axis];
        double cell_velocity = geometry.getVelocity()[axis];
        double cell_radius = geometry.getRadius();

        double elasticity = Constants.get("COLLISION_ELASTICITY");
        if(axis_face.equals(AxisFace.MAX)){
            if(position - cell_radius < cell_position){
                return -cell_velocity * elasticity;
            }
        }else{
            if(position + cell_radius > cell_position){
                return -cell_velocity * elasticity;
            }
        }
        return cell_velocity;
    }

    @Override
    public double calculatePositionFromBoundary(Geometry geometry, int axis){
        double cell_position = geometry.getTemporaryMassLocation()[axis];
        double cell_radius = geometry.getRadius();

        if(axis_face.equals(AxisFace.MAX)){
            if(position - cell_radius < cell_position){
                return position - cell_radius;
            }
        }else{
            if(position + cell_radius > cell_position){
                return position + cell_radius;
            }
        }
        return cell_position;
    }

    public double wrap(double cell_position){
        if(axis_face.equals(AxisFace.MAX))
            if(cell_position >= position)
                return position - 0.001;
            else if(cell_position <= position)
                return position + 0.001;
        return position;
    }

    public String getID(){
        return "solid";
    }

    /** Parse simbiotics.utils.json data (import/load) **/
    public void parseJSONParameters(JSONObject module_data){
        super.parseJSONParameters(module_data);
   }
}
