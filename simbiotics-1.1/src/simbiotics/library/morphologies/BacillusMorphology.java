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

import simbiotics.core.engine.Library;
import simbiotics.plugs.base.Morphology;
import simbiotics.plugs.base.Geometry;
import simbiotics.library.agents.Cell;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.BluePrint;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.library.structures.Position;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 25/02/17.
 */
public class BacillusMorphology extends Morphology implements iHaveMechanism {

    public double length = 1.0;
    public double radius = 0.5;

    private ArrayList<BluePrint> blueprint = new ArrayList<>();

    public BacillusMorphology(){
        super("bacillus");
        MechanismResolver.add(this);
        body_type = "extended";
    }
    public BacillusMorphology(double length){
        this();
        this.length = length;
    }
    public BacillusMorphology(double length, double radius){
        this();
        this.length = length;
        this.radius = radius;
    }
    public BacillusMorphology getCopy(){
        BacillusMorphology capsular = new BacillusMorphology();
        capsular.morphology_id = morphology_id;
        capsular.length = length;
        capsular.radius = radius;

        if(parent_position != null)
            capsular.parent_position = parent_position.getCopy();

        if(blueprint != null)
            for(BluePrint entry : this.blueprint)
                capsular.addBluePrint(entry.getCopy());

        return capsular;
    }
    public void resolveMechanism(){
        if(blueprint != null)
            if(blueprint.size() != 0)
                return;
        addToBody("sphere", new Double[]{-length/2, 0.0, 0.0}, true);
        addToBody("sphere", new Double[]{length/2, 0.0, 0.0});
    }

    public void addToBody(String geometry_id, Double[] position){
        addToBody(geometry_id, position, false);
    }
    public void addToBody(String geometry_id, Double[] position, boolean is_parent){
        Position the_position = new Position(position);
        if(is_parent)
            this.parent_position = the_position;

        if(order == null)
            order = new ArrayList<>();
        order.add(the_position);

        if(blueprint == null)
            blueprint = new ArrayList<>();
        blueprint.add(new BluePrint(the_position, geometry_id));
    }

    public void addBluePrint(BluePrint blueprint_entry){
        if(blueprint == null)
            blueprint = new ArrayList<>();
        blueprint.add(blueprint_entry);
    }

    public void install(Cell cell, double[] position){

        // get the map containing the individual positions and geometry types in this cell body
        HashMap<Position, String> geometries = new HashMap<>();

        for(BluePrint entry : blueprint)
            geometries.put(entry.position, entry.geometry_id);

        // get the position marked as the parent geometry position
        Position parent_position = getParentPosition();
        if(parent_position == null)
            parent_position = blueprint.get(0).position;

        // get (a copy of) the geometry which is marked as the parent geometry (...we resolve it by the parent position above)
        String parent_geometry_type = getParentType();
        Geometry parent_geometry = Library.getGeometry(parent_geometry_type).getCopy();
        parent_geometry.birth_diameter = radius * 2;
        parent_geometry.diam = radius * 2;


        // calculate the parents position
        double[] actual_position = position.clone();
        actual_position[0] += parent_position.getX();
        actual_position[1] += parent_position.getY();
        actual_position[2] += parent_position.getZ();

        // install this geometry as the parent
        CapsularBody body = new CapsularBody(body_type);
        cell.installBody(body);
        body.addParentGeometry(parent_geometry, actual_position);
        body.setBirthLength(length);
        body.setBirthDiameter(radius * 2);

        double diameter_variation = parent_geometry.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
        double diameter = parent_geometry.getBirthDiameter() - (diameter_variation / 2) + (Math.random() * diameter_variation);
        //parent_geometry.setDensityByTargetDiameter(diameter);

        // install all of the child geometries
        Geometry child = null;
        if(getOrder() == null){
            order = new ArrayList<>();
            for(BluePrint entry : blueprint){
                order.add(entry.position);
            }
        }

        for(Position local_position : getOrder()){

            // if this is the parent geometry, don't install it again
            if(local_position.equals(parent_position))
                continue;

            // get (a copy of) the geometry and local position
            Geometry geometry = Library.getGeometry(geometries.get(local_position)).getCopy();
            geometry.birth_diameter = radius * 2;
            geometry.diam = radius * 2;

            // calculate the actual position of the child
            actual_position = position.clone();
            actual_position[0] += local_position.getX();
            actual_position[1] += local_position.getY();
            actual_position[2] += local_position.getZ();

            // add some random variable the orientation
         //   actual_position[0] -= 0.1 + (Math.random() * 0.2);
         //   actual_position[1] -= 0.1 + (Math.random() * 0.01);
            //  actual_position[2] -= 0.1 + (Math.random() * 0.2);

            // get (a copy of) the child geometry
            child = geometry.getCopy();

            // install the child geometry into the cell at the actual position, and link it to the parent (through a physical bond)
            body.addChildGeometry(child, actual_position, parent_geometry);

            // set the 'parent' to be this child (it's not the parent of the cell, just the geometry which is the 'parent' of the
            // next geometry to be added [a physical bond connects 'parent' and child, creating a chain])
            parent_geometry = child;

            diameter_variation = geometry.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
            diameter = geometry.getBirthDiameter() - (diameter_variation / 2) + (Math.random() * diameter_variation);
            geometry.setDiameter(diameter, false);
        }
        body.calculateMass();
    }

    public String getParentType(){
        for(BluePrint entry : blueprint)
            if(entry.position.equals(parent_position))
                return entry.geometry_id;
        return "sphere";
    }

    public void addGeometry(Geometry geometry, Position position){
        if(order == null)
            order = new ArrayList<>();
        order.add(position);
        if(geometries == null)
            geometries = new HashMap<>();
        geometries.put(position, geometry);
        if(blueprint == null)
            blueprint = new ArrayList<>();
        blueprint.add(new BluePrint(position, geometry.getType()));
    }
}
