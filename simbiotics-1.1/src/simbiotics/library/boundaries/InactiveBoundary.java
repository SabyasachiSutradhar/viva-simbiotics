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

import simbiotics.utils.json.JSONObject;
import simbiotics.core.boundaries.BoundaryCondition;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.orientation.AxisFace;

/**
 * Created by jonny on 21/02/16.
 */
public class InactiveBoundary extends BoundaryCondition {

    /** Constructors and copy **/
    public InactiveBoundary(){
        super();
    }
    public InactiveBoundary(AxisFace axis_face){
        super();
        setAxisFace(axis_face);
    }
    public InactiveBoundary(BoundaryData properties){
        super(properties);
    }
    public InactiveBoundary(double position){
        super(position);
    }
    public InactiveBoundary(double position, AxisFace axis_face){
        super(position, axis_face);
    }
    public BoundaryCondition getCopy(){
        InactiveBoundary solid_boundary = new InactiveBoundary(position, axis_face);
        solid_boundary.setPropertyObject(getPropertyObject().getCopy());
        return solid_boundary;
    }

    @Override
    public double calculateVelocityFromBoundary(Geometry geometry, int axis){
        double cell_velocity = geometry.getVelocity()[axis];
        return cell_velocity;
    }

    @Override
    public double calculatePositionFromBoundary(Geometry geometry, int axis){
        double cell_position = geometry.getTemporaryMassLocation()[axis];
        return cell_position;
    }

    public String getID(){
        return "inactive";
    }

    public double wrap(double cell_position){
        return position;
    }

    /** Parse simbiotics.utils.json data (import/load) **/
    public void parseJSONParameters(JSONObject module_data){
        super.parseJSONParameters(module_data);
   }
}
