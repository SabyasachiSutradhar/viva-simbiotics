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

import simbiotics.plugs.interfaces.iCopiable;
import simbiotics.plugs.interfaces.iState;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 29/10/15.
 */
public class State<tData extends iCopiable> implements iState<tData> {

    // state id

    @DomainBinding(target="states")
    public String state_id = "";

    @TypeBinding(type="states")
    public String state_type = "";

    // state activity (active/on [true] or inhibited/off [false])
    public boolean active = true;

    // state value
    public tData data;
    private tData future_data;

    /** Constructors **/
    public State(){
        this.state_type = "state";
        this.state_id = "state";
    }
    public State(tData data){
        this.state_id = "state";
        this.state_type = "state";
        this.data = data;
        this.future_data = data;
    }
    public State(String state_id){
        this.state_id = state_id;
        this.state_type = "state";
    }
    public State(String state_id, tData data){
        this.state_id = state_id;
        this.data = data;
        this.future_data = data;
        this.state_type = "state";
    }
    public State(String state_id, String state_type){
        this.state_id = state_id;
        this.state_type = state_type;
    }
    public State(String state_id, boolean active){
        this(state_id);
        this.active = active;
        this.state_type = "state";
    }
    public State(String state_id, String state_type, boolean active){
        this(state_id, state_type);
        this.active = active;
    }
    public State(String state_id, String state_type, tData data){
        this(state_id, state_type);
        this.data = data;
        this.future_data = data;
    }
    public State(String state_id, String state_type, boolean active, tData data){
        this(state_id, state_type, active);
        this.data = data;
        this.future_data = data;
    }

    /** Get a copy of the state **/
    public State getCopy() {
        return new State(state_id, state_type, active, data == null ? null : data.getCopy());
    }
    public State divide(double volume_ratio){
        return new State(state_id, state_type, active, data == null ? null : data.divide(volume_ratio));
    }
    public void update(){
        data = future_data;
    }
    /** Getters and setters **/
    public String getStateId(){
        return state_id;
    }
    public String getStateType(){
        return state_type;
    }
    public void setStateId(String state_id){
        this.state_id = state_id;
    }
    public boolean isActive(){
        return active;
    }
    public void setActive(boolean active){
        this.active = active;
    }
    public tData getValue(){
        return data;
    }
    public void setValue(tData data){
        this.future_data = data;
    }
    public String toString(){
        return state_id + "[" + active + "]";
    }
    public boolean hasData(){ return data != null; }
    public void addData(tData data){
        setValue(data);
    }
    public void setStateType(String state_type){
        this.state_type = state_type;
    }
    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}
