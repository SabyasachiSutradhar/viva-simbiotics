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

package simbiotics.plugs.base;

import simbiotics.plugs.interfaces.iMorphology;
import simbiotics.library.structures.Position;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 26/02/17.
 */
public abstract class Morphology implements iMorphology {

    //////////////////////////////////////////////////////
    ////////        Cell body description      ///////////
    //////////////////////////////////////////////////////

    /** Map of geometry position, to the geometry try **/
    protected HashMap<Position, Geometry> geometries;

    /** Ordered list of geometry positions (the order in which to load them **/
    protected ArrayList<Position> order;

    /** The position of the parent geometry (it corresponds to one of the positions in the 'geometries' and 'order' containers **/
    protected Position parent_position;

    /** The type of the body **/
    protected String body_type = "singular";

    @TypeBinding(type="morphologies")
    public String morphology_type;
    public void setMorphologyType(String morphology_type){
        this.morphology_type = morphology_type;
    }
    public String getMorphologyType(){
        return morphology_type;
    }

    @DomainBinding(target="morphologies")
    public String morphology_id;
    public void setMorphologyId(String morphology_id){
        this.morphology_id = morphology_id;
    }
    public String getMorphologyId(){
        return morphology_id;
    }

    public Morphology(){}
    public Morphology(String morphology_type){
        setMorphologyType(morphology_type);
        setMorphologyId("");
    }

    //////////////////////////////////////////////////////
    ////////        Utility functions          ///////////
    //////////////////////////////////////////////////////

    public void addGeometry(Geometry geometry, Double[] position_array, boolean parent){
        addGeometry(geometry, new Position(position_array), parent);
    }
    public void addGeometry(Geometry geometry, Position position, boolean parent){
        if(parent)
            setParentPosition(position);
        addGeometry(geometry, position);
    }

    public void addGeometry(Geometry geometry, Double[] position_array){
        addGeometry(geometry, new Position(position_array));
    }

    public void addGeometry(Geometry geometry, Position position){
        if(order == null)
            order = new ArrayList<>();
        order.add(position);
        if(geometries == null)
            geometries = new HashMap<>();
        geometries.put(position, geometry);
    }

    public void setParentPosition(Position parent_position){
        this.parent_position = parent_position;
    }
    public Position getParentPosition(){
        return parent_position;
    }
    public HashMap<Position, Geometry> getGeometries(){
        return geometries;
    }
    public void setGeometries(HashMap<Position, Geometry> geometries){
        this.geometries = geometries;
    }
    public ArrayList<Position> getOrder(){
        return order;
    }
    public void setBodyType(String body_type){
        this.body_type = body_type;
    }
    public String getBodyType(){
        return body_type;
    }

}
