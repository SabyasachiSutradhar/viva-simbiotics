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

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iLink;

import java.util.ArrayList;

/**
 * Created by jonny on 24/01/16.
 */
public class Links {
    private String links_id;
    private ArrayList<iLink> links;

    /** Constructors and copy **/
    public Links(){
        links = new ArrayList<>();
    }
    public Links(String links_id){
        setLinksId(links_id);
        links = new ArrayList<>();
    }
    public Links getCopy(){
        Links new_links = new Links();
        new_links.setLinksId(links_id);

        for(iLink link : links)
            new_links.add(link.getCopy());
        return new_links;
    }

    /** Install these links into a cell **/
    public void install(iAgent cell){
        for(iLink link : links){
            link.install(cell);
            link.update();
        }
    }

    /** Update the links **/
    public void apply(){
        for(iLink link : links)
            link.update();
    }

    /** Adda link **/
    public void add(iLink link){
        links.add(link);
    }

    /** Getters and setters **/
    public ArrayList<iLink> getLinks(){
        return links;
    }
    public String getLinksId(){
        return links_id;
    }
    public void setLinksId(String links_id){
        this.links_id = links_id;
    }
}