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

package simbiotics.visualisation.ui;

import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.render.GUICanvas;
import cx3dp.gui.simulation.OutD;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.model.World;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;




public class MouseInterface implements java.awt.event.MouseListener, MouseMotionListener, MouseWheelListener, KeyListener {

    World ecm = World.getInstance();
    PhysicalNode physicalSpace;
    GUICanvas view;
    boolean aNodeIsSelected;
    int lastX = 0, lastY = 0;
    boolean rightMouseButtonPressed = false;
    boolean leftMouseButtonPressed = false;
    int x0, x1, x2, z0, z1, z2, y0;
    public int totalClicks = 0;

    public static MouseInterface instance;
    public static MouseInterface getInstance(){
        return instance;
    }
    public MouseInterface(GUICanvas view){
        instance = this;
        this.view = view;
    }

    public void mouseClicked(MouseEvent e) {
        if(e.getClickCount()>=2){
            totalClicks = 0;
            view.setScale(Math.pow(2, totalClicks));
            lastX = 0;
            lastY = 0;
            view.getParent().repaint();
            view.getParent().getParent().repaint();
        }
    }



    public void mousePressed(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON3) {
            lastX = e.getX();
            lastY = e.getY();
            rightMouseButtonPressed = true;
        }
        if (e.getButton() == MouseEvent.BUTTON1) {
            lastX = e.getX();
            lastY = e.getY();
            leftMouseButtonPressed = true;
        }

    }

    public void mouseReleased(MouseEvent e) {
        if (e.getButton() == MouseEvent.BUTTON3) {
            rightMouseButtonPressed = false;
        }
        if (e.getButton() == MouseEvent.BUTTON1) {
            leftMouseButtonPressed = false;
        }

        view.getParent().repaint();

    }


    public void mouseEntered(MouseEvent arg0) {
        // TODO Auto-generated method stub
    }

    public void mouseExited(MouseEvent arg0) {
        // TODO Auto-generated method stub
    }

    public void mouseDragged(MouseEvent e) {
        double xd = e.getX() - lastX;
        double yd = e.getY() - lastY;

        if(rightMouseButtonPressed){
            view.rotateAroundY(xd * 0.005);
            view.rotateAroundX(-yd * 0.005);
        }

        if(leftMouseButtonPressed){
            view.moveCenter(Axis.X, -xd);
            view.moveCenter(Axis.Y, -yd);
        }

        lastX = e.getX();
        lastY = e.getY();
        view.getParent().repaint();
    }

    public void mouseMoved(MouseEvent e) {
        // TODO Auto-generated method stub
    }

    /** Scrolled the mouse wheel **/
    public void mouseWheelMoved(MouseWheelEvent e) {
        int clicks = e.getWheelRotation();

        if(clicks < 0){
            for(int i = 0; i < Math.abs(clicks); i++){
                totalClicks--;
                view.setScale(Math.pow(2, totalClicks));
            }
        }

        else{
            for(int i = 0; i < Math.abs(clicks); i++){
                totalClicks++;
                view.setScale(Math.pow(2, totalClicks));
            }
        }

        view.getParent().repaint();
    }

    /** Pressed a keyboard key **/
    public void keyPressed(KeyEvent e) {
        OutD.println(e.getKeyCode());
        switch (e.getKeyCode()) {
            case 107:
                view.rotateAroundZ(-0.05);
                break;
            case 109:
                view.rotateAroundZ(0.05);
                break;
            case 37:
                view.rotateAroundY(-0.05);
                break;
            case 39:
                view.rotateAroundY(0.05);
                break;
            case 38:
                view.rotateAroundX(0.05);
                break;
            case 40:
                view.rotateAroundX(-0.05);
                break;
            case 45:
            case 49:
                totalClicks--;
                view.setScale(Math.pow(2, totalClicks));
                view.getParent().repaint();
                break;
            case 61:
            case 50:
                totalClicks++;
                view.setScale(Math.pow(2, totalClicks));
                view.getParent().repaint();
                break;
            default:
                OutD.println(e.getKeyCode());
                break;
        }

    }

    public void keyReleased(KeyEvent e) {
        // TODO Auto-generated method stub

    }

    public void keyTyped(KeyEvent e) {
        // TODO Auto-generated method stub

    }



}
