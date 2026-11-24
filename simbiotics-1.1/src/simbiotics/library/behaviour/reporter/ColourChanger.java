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

package simbiotics.library.behaviour.reporter;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;

import java.awt.*;

/**
 * Created by jonny on 30/06/15.
 */
public class ColourChanger extends Behaviour {

    // probability of a conjugation event upon collision
    private boolean previous_state;
    private boolean state_changed;
    private Color colour;

    private String state;

    /** Conjugation Constructor(s) **/
    public ColourChanger(String species){
        this.behaviour_type = "colour_changer";
        previous_state = active;
        state_changed = false;
        colour = World.getInstance().getCellColour(species);
    }
    public ColourChanger(){
        this.behaviour_type = "colour_changer";
        previous_state = active;
        state_changed = false;
        colour = new Color(50, 50, 50, 100);
    }

    public void apply(){
        //System.out.println(state);
        if(state_changed)
            agent.setColor(colour);
    }

    /** Run the module at each iteration **/
    public void run(){
        //if(previous_state == active)
        //    return;

        state = "NONE";
        colour = World.getInstance().getCellColour(agent.getAgentType());

        if(agent.getState("THRESHOLD_1").isActive()){
            colour = new Color(138, 216, 149, 150);
            state = "THRESHOLD_1";
        }

        if(agent.getState("THRESHOLD_2").isActive()){
            colour = new Color(216, 189, 88, 150);
            state = "THRESHOLD_2";
        }

        if(agent.getState("THRESHOLD_3").isActive()){
            colour = new Color(216, 81, 54, 150);
            state = "THRESHOLD_3";
        }

        if(agent.getState("THRESHOLD_4").isActive()){
            colour = new Color(216, 74, 161, 150);
            state = "THRESHOLD_4";
        }

        if(agent.getState("THRESHOLD_5").isActive()){
            colour = new Color(134, 55, 216, 150);
            state = "THRESHOLD_5";
        }

        previous_state = active;
        state_changed = true;
    }

    /** Get a copy of this module **/
    @Override
    public iBehaviour getCopy() {
        ColourChanger colour = new ColourChanger();
        colour.behaviour_id = behaviour_id;
        colour.inheritance_probability = inheritance_probability;
        return colour;
    }
}
