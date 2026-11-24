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
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 23/01/16.
 */
public class BindBehaviourActivityToState extends Link<iState, iBehaviour> {

    public String behaviour_id = "";
    public String state_id = "";
    public boolean inverted = false;

    protected iBehaviour behaviour;
    protected iState state;

    public BindBehaviourActivityToState(){
        super("behaviour_to_state");
    }
    public BindBehaviourActivityToState(String link_type){
        super(link_type);
    }
    public BindBehaviourActivityToState(String behaviour_id, String state_id){
        this();
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
    }
    public BindBehaviourActivityToState(String link_id, String link_type, String behaviour_id, String state_id, boolean inverted){
        this();
        this.link_id = link_id;
        this.link_type = link_type;
        this.behaviour_id = behaviour_id;
        this.state_id = state_id;
        this.inverted = inverted;
    }
    public BindBehaviourActivityToState getCopy(){
        return new BindBehaviourActivityToState(link_id, link_type, behaviour_id, state_id, inverted);
    }

    public void update(){
        state.setActive(inverted ? !behaviour.isActive() : behaviour.isActive());
    }
    public void install(iAgent cell){
        behaviour = cell.getCellModuleByKey(behaviour_id);
        if(behaviour == null){
            behaviour = cell.getCellModule(behaviour_id);
            if(behaviour == null)
                System.out.println("BehaviourToStateLink.install() : Error! Behaviour null: " + behaviour_id);
        }
        state = cell.getState(state_id);
    }

    public void setA(String state_id){
        this.state_id = state_id;
    }
    public void setA(iState state) {
        this.state = state;
    }

    public void setB(String behaviour_id){
        this.behaviour_id = behaviour_id;
    }
    public void setB(iBehaviour behaviour) {
        this.behaviour = behaviour;
    }

    public iState getA() {
        return state;
    }
    public iBehaviour getB() {
        return behaviour;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        behaviour_id = is.readUTF();
        state_id = is.readUTF();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeUTF(behaviour_id);
        os.writeUTF(state_id);
    }
}
