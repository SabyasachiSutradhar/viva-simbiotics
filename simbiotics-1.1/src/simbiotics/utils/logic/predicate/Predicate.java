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

package simbiotics.utils.logic.predicate;

import simbiotics.utils.logic.operators.BooleanOperator;

/**
 * Created by jonny on 18/01/16.
 */
public class Predicate implements iPredicate {

    // expression elements
    private iPredicate element_a;
    private iPredicate element_b;

    // expression operator
    private BooleanOperator operator;

    // negation variables0
    private boolean negate_a;
    private boolean negate_b;
    private boolean negate_expression;

    // evaluation variables
    private boolean intermediate_a;
    private boolean intermediate_b;
    private boolean result;

    /** Constructors **/
    public Predicate(iPredicate element_a){
        this.element_a = element_a;
        this.element_b = null;
    }
    public Predicate(iPredicate element_a, boolean negate_a){
        this(element_a);
        this.negate_a = negate_a;
    }
    public Predicate(iPredicate element_a, iPredicate element_b, BooleanOperator operator){
        this.element_a = element_a;
        this.element_b = element_b;
        this.operator = operator;
        this.negate_expression = false;
        this.negate_a = false;
        this.negate_b = false;
    }
    public Predicate(iPredicate element_a, iPredicate element_b, BooleanOperator operator, boolean negate_expression){
        this(element_a, element_b, operator);
        this.negate_expression = negate_expression;
        this.negate_a = false;
        this.negate_b = false;
    }
    public Predicate(iPredicate element_a, iPredicate element_b, BooleanOperator operator, boolean negate_a, boolean negate_b){
        this(element_a, element_b, operator);

        if(negate_b)    this.negate_b = true;
        else            this.negate_b = this.negate_a;

        this.negate_a = negate_a;
    }
    public Predicate(iPredicate element_a, iPredicate element_b, BooleanOperator operator, boolean negate_a, boolean negate_b, boolean negate_expression){
        this(element_a, element_b, operator, negate_a, negate_b);
        this.negate_expression = negate_expression;
    }

    /** Evaluate the predicate expression (recursively solve sub-predicates and 'bubble up' solution) **/
    public boolean evaluate(){
        return result;
    }

    public String toString(){
        return "<" + (negate_a ? "!" : "") + element_a + "("+element_a.getState()+") " + operator + " " + (negate_b ? "!" : "") + element_b + "("+element_a.getState()+")>";
    }

    public boolean getState(){
        return result;
    }

    public boolean isComposite(){
        return element_b != null;
    }

    public void negateA(boolean negate_a){
        this.negate_a = negate_a;
    }

    public void negateB(boolean negate_b){
        this.negate_b = negate_b;
    }
}
