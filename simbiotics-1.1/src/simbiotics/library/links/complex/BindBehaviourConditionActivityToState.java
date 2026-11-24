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

import simbiotics.library.behaviour.motility._testing.Flagellar;
import simbiotics.library.links.basic.BindBehaviourActivityToState;

public class BindBehaviourConditionActivityToState extends BindBehaviourActivityToState {

        public BindBehaviourConditionActivityToState(){
            super("biofilm_sensor");
        }
        public BindBehaviourConditionActivityToState(String behaviour_id, String state_id){
            super("biofilm_sensor");
            this.behaviour_id = behaviour_id;
            this.state_id = state_id;
        }

        public void update(){
            state.setActive(((Flagellar)behaviour).hasGrown());
        }


        public BindBehaviourConditionActivityToState getCopy(){
            return new BindBehaviourConditionActivityToState(behaviour_id, state_id);
        }
}