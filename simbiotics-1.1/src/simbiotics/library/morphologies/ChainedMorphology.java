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

package simbiotics.library.morphologies;

import simbiotics.plugs.interfaces.iHaveMechanism;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.Morphology;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.agents.Cell;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Position;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 25/02/17.
 */
public class ChainedMorphology extends Morphology implements iHaveMechanism {

    public HashMap<Pair, String> body_types;

    public ChainedMorphology(){
        super("chained");
        morphology_id = "chained";
        body_type = "extended";
    }

    public ChainedMorphology getCopy(){
        ChainedMorphology chained = new ChainedMorphology();



        /////////// DO THIS




        return chained;
    }

    @Override
    public void resolveMechanism(){

      /*  for(BluePrint blueprint : morphology_blueprint){
            Geometry geometry = Library.getGeometry(blueprint.geometry_id);

            addGeometry(geometry, blueprint.position);
        }
        addGeometry(new Sphere(1.0), new Double[]{9.0, 0.0, 0.0}, true);
        addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0});
        addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 0.0});
        addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 0.0});
        addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 0.0});
        addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 0.0});
        addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 0.0});*/
    }

    public void addGeometry(Geometry geometry, Double[] position_array, String body_type){
        addGeometry(geometry, new Position(position_array), body_type);
    }
    public void addGeometry(Geometry geometry, Position position, String body_type){
        if(order == null)
            order = new ArrayList<>();
        order.add(position);
        if(geometries == null)
            geometries = new HashMap<>();
        geometries.put(position, geometry);

        if(body_types == null)
            body_types = new HashMap<>();
        body_types.put(new Pair(order.get(order.size()-2), position), body_type);
    }

    public void install(Cell cell, double[] position){

        // get the map containing the individual positions and geometry types in this cell body
        HashMap<Position, Geometry> geometries = getGeometries();

        // get the position marked as the parent geometry position
        Position parent_position = getParentPosition();

        // get (a copy of) the geometry which is marked as the parent geometry (...we resolve it by the parent position above)
        Geometry parent_geometry = geometries.get(parent_position).getCopy();

        // calculate the parents position
        double[] actual_position = position.clone();
        actual_position[0] += parent_position.getX();
        actual_position[1] += parent_position.getY();
        actual_position[2] += parent_position.getZ();

        // install this geometry as the parent
        ChainedBody body = new ChainedBody(body_type);
        cell.installBody(body);
        body.addParentGeometry(parent_geometry, actual_position);

        double diameter_variation = parent_geometry.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
        double diameter = parent_geometry.getBirthDiameter() - (diameter_variation / 2) + (Math.random() * diameter_variation);
        parent_geometry.setDiameter(diameter, true);

        // install all of the child geometries
        Geometry child = null;
        for(Position local_position : getOrder()){

            // if this is the parent geometry, don't install it again
            if(local_position.equals(parent_position))
                continue;

            // get (a copy of) the geometry and local position
            Geometry geometry = geometries.get(local_position).getCopy();

            // calculate the actual position of the child
            actual_position = position.clone();
            actual_position[0] += local_position.getX();
            actual_position[1] += local_position.getY();
            actual_position[2] += local_position.getZ();

            // get (a copy of) the child geometry
            child = geometry.getCopy();

            // install the child geometry into the cell at the actual position, and link it to the parent (through a physical bond)
            String body_type = null;
            if(body_types != null)
            body_type = body_types.get(new Pair(parent_position, local_position));

            if(body_type == null)
                body.addChildGeometry(child, actual_position, parent_geometry);
            else
                body.installChildGeometry(child, actual_position, parent_geometry, body_type);


            // set the 'parent' to be this child (it's not the parent of the cell, just the geometry which is the 'parent' of the
            // next geometry to be added [a physical bond connects 'parent' and child, creating a chain])
            parent_geometry = child;
            parent_position = local_position;
            diameter_variation = geometry.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
            diameter = geometry.getBirthDiameter() - (diameter_variation / 2) + (Math.random() * diameter_variation);
            geometry.setDiameter(diameter, true);
        }
    }
}
