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
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.model.World;
import simbiotics.utils.json.JSONObject;

/**
 * Created by jonny on 21/02/16.
 */
public class NoReturnBoundary extends BoundaryCondition {

    /** Constructors and copy **/
    public NoReturnBoundary(){
        this(0);
    }
    public NoReturnBoundary(double position){
        super(position);
    }
    public NoReturnBoundary(double position, AxisFace axis_face){
        super(position, axis_face);
    }
    public BoundaryCondition getCopy(){
        return new NoReturnBoundary(position, axis_face);
    }

    /** Calculate the velocity when colliding with this boundary **/
    @Override
    public double calculateVelocityFromBoundary(Geometry geometry, int axis){
        return geometry.getVelocity()[axis];
    }

    /** Calculat the position when colliding with Wthis boundary **/
    @Override
    public double calculatePositionFromBoundary(Geometry geometry, int axis){
        double cell_position = geometry.getTemporaryMassLocation()[axis];
        double cell_radius = geometry.getRadius();

        // check if the geometry has escaped the boundaries
        if(position < (cell_position + cell_radius) || position > (cell_position - cell_radius))
            escape(geometry);

        return cell_position;
    }

    public String getID(){
        return "no_return";
    }

    /** Process a geometry which has left a no return boundary **/
    public void escape(Geometry geometry){
        World.getInstance().removeGeometry(geometry);
    }

    /** Parse simbiotics.utils.json data (import/load) **/
    public void parseJSONParameters(JSONObject module_data){
        super.parseJSONParameters(module_data);
    }
}
