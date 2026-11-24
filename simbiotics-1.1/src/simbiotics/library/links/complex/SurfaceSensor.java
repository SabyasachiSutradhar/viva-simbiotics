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

package simbiotics.library.links.complex;

import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.links.basic.BindBehaviourActivityToState;

public class SurfaceSensor extends BindBehaviourActivityToState {

    public SurfaceSensor(){
        super("surface_sensor");
    }
    public SurfaceSensor(String behaviour_id, String state_id){
        super("surface_sensor");
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
    }
    public SurfaceSensor(String behaviour_id, String state_id, boolean inverted){
        super("surface_sensor");
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.inverted = inverted;
    }
    public SurfaceSensor(String link_id, String link_type, String behaviour_id, String state_id, boolean inverted){
        super("surface_sensor");
        this.link_id = link_id;
        this.link_type = link_type;
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.inverted = inverted;
    }

    public void update(){
        if(behaviour.getAgent().<CellAdhesion>getCellModuleByKeyCasted(behaviour_id).bondedWithSurface())
            state.setActive(true);
        else
            state.setActive(false);

        if(inverted)
            state.setActive(!state.isActive());
    }

    public SurfaceSensor getCopy(){
        return new SurfaceSensor(link_id, link_type, behaviour_id, state_id, inverted);
    }

}