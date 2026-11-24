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
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.orientation.AxisFace;

/**
 * Created by jonny on 21/02/16.
 */
public class BactostatTestBoundary extends BoundaryCondition {

    private int escapees_min;
    private int escapees_max;

    /** Constructors and copy **/
    public BactostatTestBoundary(){
        this(0);
    }
    public BactostatTestBoundary(double position){
        super(position);
    }
    public BoundaryCondition getCopy(){
        return new BactostatTestBoundary(position);
    }

    /** Calculate the velocity when colliding with this boundary **/
    @Override
    public double calculateVelocityFromBoundary(Geometry geometry, int axis){
        return geometry.getVelocity()[axis];
    }

    /** Calculate the position when colliding with this boundary **/
    @Override
    public double calculatePositionFromBoundary(Geometry geometry, int axis){
        double cell_position = geometry.getTemporaryMassLocation()[axis];

        if(!geometry.awake)
            return cell_position;

        // check if the geometry has escaped the boundaries
        if(axis_face.equals(AxisFace.MAX)){
            if(position < cell_position){
                geometry.wrapped(axis, 1);
                escapees_max++;
                return (position + (cell_position - position) + 0.01);
            }
        }

        else if(axis_face.equals(AxisFace.MIN)){
            if(position > cell_position){
                geometry.wrapped(axis, -1);
                escapees_min++;
                return (position - (position - cell_position) - 0.01);
            }
        }

        geometry.awake = true;
        return cell_position;
    }

    /** Process a geometry which has left a no return boundary **/
    public void escape(Geometry geometry){
        //World.getInstance().removeCell((iCell) geometry.getAgent());
        //World.getInstance().removeGeometry(geometry);
        geometry.awake = false;
    }

    public String getID(){
        return "bactostat";
    }

    /** Parse simbiotics.utils.json data (import/load) **/
    public void parseJSONParameters(JSONObject module_data){
        super.parseJSONParameters(module_data);
    }

    public String toString(){
        return escapees_max + ", " + escapees_min;
    }
}
