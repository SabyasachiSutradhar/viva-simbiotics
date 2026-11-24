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

package simbiotics.utils.logic.network;

import simbiotics.utils.logic.operators.BooleanOperator;

import java.util.ArrayList;

/**
 * Created by jonny on 31/01/16.
 */
public class Transitions {

    public class Transition {
        private String state_a;
        private String state_b;
        private String transition;
        private BooleanOperator operator;
        public Transition(String state_a, String transition, String state_b){
            setStateA(state_a);
            setStateB(state_b);
            setTransition(transition);
        }
        public Transition(String state_a, String transition, String state_b, String operator){
            this(state_a, transition, state_b);
            switch(operator){
                case "AND":     this.operator = BooleanOperator.AND;    break;
                case "OR":      this.operator = BooleanOperator.OR;     break;
            }
        }
        public Transition(String state_a, String transition, String state_b, BooleanOperator operator){
            this(state_a, transition, state_b);
            setOperator(operator);
        }

        public String getStateA() {
            return state_a;
        }
        public void setStateA(String state_a) {
            this.state_a = state_a;
        }
        public String getStateB() {
            return state_b;
        }
        public void setStateB(String state_b) {
            this.state_b = state_b;
        }
        public String getTransition() {
            return transition;
        }
        public void setTransition(String transition) {
            this.transition = transition;
        }

        public Transition getCopy(){
            return new Transition(state_a, transition, state_b);
        }

        public BooleanOperator getOperator(){
            return operator;
        }
        public void setOperator(BooleanOperator operator){
            this.operator = operator;
        }
    }

    public Transitions getCopy() {
        Transitions new_transitions = new Transitions();

        for(Transition transition : transitions)
            new_transitions.add(transition.state_a, transition.transition, transition.state_b, transition.getOperator());

        return new_transitions;
    }

    private String transitions_id;
    private ArrayList<Transition> transitions;

    public Transitions(){
        transitions = new ArrayList<>();
    }

    public void add(String state_a, String transition, String state_b){
        transitions.add(new Transition(state_a, transition, state_b));
    }
    public void add(String state_a, String transition, String state_b, String operator){
        transitions.add(new Transition(state_a, transition, state_b, operator));
    }
    public void add(String state_a, String transition, String state_b, BooleanOperator operator){
        transitions.add(new Transition(state_a, transition, state_b, operator));
    }

    public ArrayList<Transition> getAll(){
        return transitions;
    }
    public String getTransitionsId(){
        return transitions_id;
    }
    public void setTransitionsId(String transitions_id){
        this.transitions_id = transitions_id;
    }
}
