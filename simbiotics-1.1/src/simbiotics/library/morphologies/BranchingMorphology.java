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

import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.Morphology;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.agents.Cell;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Position;

import java.util.HashMap;

/**
 * Created by jonny on 25/02/17.
 */
public class BranchingMorphology extends Morphology {

    public HashMap<Position, Position> branches_map;
    public HashMap<Pair, String> body_types;

    public BranchingMorphology(){
        super("branching");
        morphology_id = "branching";
        body_type = "extended";
    }

    public BranchingMorphology getCopy(){
        BranchingMorphology branching = new BranchingMorphology();



        /////////// DO THIS




        return branching;
    }

    public void addGeometry(Geometry geometry, Position position, Position parent_position){
        if(branches_map == null)
            branches_map = new HashMap<>();
        branches_map.put(position, parent_position);
        addGeometry(geometry, position);




    }
    public void addGeometry(Geometry geometry, Position position, Position parent_position, String body_type){
        if(branches_map == null)
            branches_map = new HashMap<>();
        branches_map.put(position, parent_position);

        addGeometry(geometry, position);

        if(body_types == null)
            body_types = new HashMap<>();
        body_types.put(new Pair(parent_position, position), body_type);

    }

    public void install(Cell cell, double[] position){

        // store the actual geometry for the branch positions (not the template)
        HashMap<Position, Geometry> branch_geometries = new HashMap<>();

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
        BranchingBody body = new BranchingBody(body_type);
        cell.installBody(body);
        body.addParentGeometry(parent_geometry, position);

        branch_geometries.put(parent_position, parent_geometry);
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
            branch_geometries.put(local_position, geometry);

            // calculate the actual position of the child
            actual_position = position.clone();
            actual_position[0] += local_position.getX();
            actual_position[1] += local_position.getY();
            actual_position[2] += local_position.getZ();

            // get (a copy of) the child geometry
            child = geometry;

            // install the child geometry into the cell at the actual position, and link it to the parent (through a physical bond)
            Position branch_parent_position = branches_map.get(local_position);
            Geometry branch_parent = branch_geometries.get(branch_parent_position);

            String body_type = null;
            if(body_types != null)
                body_type = body_types.get(new Pair(branch_parent_position, local_position));

            if(body_type == null)
                body.addChildGeometry(child, actual_position, branch_parent);
            else
                body.installChildGeometry(child, actual_position, branch_parent, body_type);

            diameter_variation = geometry.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
            diameter = geometry.getBirthDiameter() - (diameter_variation / 2) + (Math.random() * diameter_variation);
            geometry.setDiameter(diameter, true);
        }
    }
}
