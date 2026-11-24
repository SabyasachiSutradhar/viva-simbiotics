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

package simbiotics.library.links.basic;

import simbiotics.plugs.base.Link;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 23/01/16.
 */
public class StateStateLink extends Link<iState, iState> {


    // state IDs
    @DomainBinding(target="states")
    public String state_a_id = "";

    @DomainBinding(target="states")
    public String state_b_id = "";

    public double delay = 0;
    public boolean inverted = false;

    protected iAgent cell;

    // state objects
    protected iState state_a;
    protected iState state_b;

    // delay between update
    protected double counter;

    // previous state;
    protected boolean previous_state;

    // is the timer activated
    protected boolean timer_active;


    /** Constructors and copy **/
    public StateStateLink(){
        super("state_to_state");
    }
    public StateStateLink(String link_type){
        super(link_type);
    }
    public StateStateLink(String state_a_id, String state_b_id){
        this(state_a_id, 0, state_b_id);
    }
    public StateStateLink(String state_a_id, String state_b_id, boolean inverted){
        this(state_a_id, 0, state_b_id);
        this.inverted = inverted;
    }
    public StateStateLink(String state_a_id, double delay, String state_b_id){
        this();
        this.state_a_id = state_a_id;
        this.state_b_id = state_b_id;
        this.delay = delay;
        this.counter = 0;
        this.timer_active = false;
    }
    public StateStateLink(String state_a_id, double delay, String state_b_id, boolean inverted){
        this();
        this.state_a_id = state_a_id;
        this.state_b_id = state_b_id;
        this.delay = delay;
        this.counter = 0;
        this.timer_active = false;
        this.inverted = inverted;
    }
    public StateStateLink(String link_id, String link_type, String state_a_id, double delay, String state_b_id, boolean inverted){
        this();
        this.link_id = link_id;
        this.link_type = link_type;
        this.state_a_id = state_a_id;
        this.state_b_id = state_b_id;
        this.delay = delay;
        this.counter = 0;
        this.timer_active = false;
        this.inverted = inverted;
    }
    public StateStateLink getCopy(){
        return new StateStateLink(link_id, link_type, state_a_id, delay, state_b_id, inverted);
    }

    /** Update the link **/
    public void update(){
        if(timer_active)
            if((counter += Constants.get("TIME_STEP")) > delay)
                updateState();

        if(previous_state != state_b.isActive())
            triggerTimer();
    }

    /** Trigger the timer to start **/
    public void triggerTimer(){
        previous_state = state_b.isActive();
        timer_active = true;
    }

    /** Update state a's activity to be equal to state b's **/
    public void updateState(){
        counter = 0;
        timer_active = false;
        state_a.setActive(inverted ? !state_b.isActive() : state_b.isActive());
    }

    /** Install the state-state link into a specific cell **/
    public void install(iAgent cell){
        this.cell = cell;
        state_a = cell.getState(state_a_id);
        state_b = cell.getState(state_b_id);
        if(state_a == null) System.out.println("StateStateLink.install(): Error! cell : " + cell + ", " + cell.getID() + " \tstate null! [" + state_a_id + "]");
        if(state_b == null) System.out.println("StateStateLink.install(): Error! cell : " + cell + ", " + cell.getID() + " \tstate null! [" + state_b_id + "]");
        previous_state = state_b.isActive();
    }

    public void setA(String state_a_id){
        this.state_a_id = state_a_id;
    }
    public void setA(iState state_a) {
        this.state_a = state_a;
    }
    public void setB(String state_b_id){
        this.state_b_id = state_b_id;
    }
    public void setB(iState state_b) {
        this.state_b = state_b;
    }
    public iState getA() {
        return state_a;
    }
    public iState getB() {
        return state_b;
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}
