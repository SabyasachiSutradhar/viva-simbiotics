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

package simbiotics.visualisation.graphics.render;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 27/11/15.
 */
public class ColourSchemeManager {
    private static HashMap<String, ColourScheme> colour_schemes;
    private static ArrayList<ColourScheme> schemes_list;
    private static ColourScheme current_scheme;
    private static int current_scheme_index;

    public static Color
            background_colour,
            boundaries_colour,
            partition_colour,
            octree_colour,
            axis_colour,
            interaction_colour;

    public static void loadDefault(){
        colour_schemes = new HashMap<>();
        schemes_list = new ArrayList<>();
        current_scheme_index = 0;

        defineScheme(new ColourScheme(
                "light",
                Color.WHITE,
                Color.DARK_GRAY,
                Color.BLUE,
                Color.ORANGE,
                Color.RED,
                Color.BLACK
        ));

        defineScheme(new ColourScheme(
                "dark",
                Color.DARK_GRAY,
                Color.BLACK,
                Color.BLUE,
                Color.ORANGE,
                Color.RED,
                new Color(170, 117, 58, 200)
        ));

        defineScheme(new ColourScheme(
                "contrast",
                Color.DARK_GRAY,
                Color.WHITE,
                Color.BLUE,
                Color.ORANGE,
                Color.RED,
                new Color(56, 143, 170, 200)
        ));

        defineScheme(new ColourScheme(
                "matrix",
                new Color(0, 0, 0, 255),
                new Color(67, 220, 162, 255),
                new Color(220, 35, 36, 255),
                new Color(105, 155, 220, 255),
                new Color(125, 153, 220, 255),
                new Color(97, 70, 170, 200)
        ));

        defineScheme(new ColourScheme(
                "matrix2",
                new Color(0, 0, 0, 255),
                new Color(98, 96, 220, 255),
                new Color(66, 220, 100, 255),
                new Color(220, 126, 54, 255),
                new Color(211, 220, 130, 255),
                new Color(72, 170, 158, 200)
        ));

        defineScheme(new ColourScheme(
                "vibrant",
                new Color(0, 0, 0, 210),
                new Color(101, 134, 220, 255),
                new Color(154, 91, 220, 255),
                new Color(54, 220, 83, 255),
                new Color(125, 153, 220, 255),
                new Color(97, 70, 170, 200)
        ));

        loadScheme("contrast");
    }

    public static void loadScheme(String scheme_id){
        ColourScheme new_scheme = colour_schemes.get(scheme_id);
        if(new_scheme == null){
            System.out.println("Colour scheme [" + scheme_id + "] does not exist");
            return;
        }
        current_scheme = new_scheme;
        background_colour = current_scheme.background_colour;
        boundaries_colour = current_scheme.boundaries_colour;
        partition_colour = current_scheme.partition_colour;
        octree_colour = current_scheme.octree_colour;
        axis_colour = current_scheme.axis_colour;
        interaction_colour = current_scheme.interaction_colour;
    }

    public static void defineScheme(ColourScheme scheme){
        colour_schemes.put(scheme.id, scheme);
        schemes_list.add(scheme);
    }


    public static ColourScheme getNextScheme(){
        return schemes_list.get( current_scheme_index = current_scheme_index + 1 == colour_schemes.size() ? 0 : current_scheme_index + 1);
    }

    public static void toggleToNextScheme(){
        loadScheme(getNextScheme().id);
    }


    public static Color getRandomColour(int alpha){
        return new Color((int)(Math.random() * 255), (int)(Math.random() * 255), (int)(Math.random() * 255), alpha);
    }

    public static Color mutateColour(Color colour, int variation){
        int red = colour.getRed();
        int green = colour.getGreen();
        int blue = colour.getBlue();
        int alpha = colour.getAlpha();

        red = red - variation + (int)(2 * variation * Math.random());
        green = green - variation + (int)(2 * variation * Math.random());
        blue = blue - variation + (int)(2 * variation * Math.random());

        red = red > 255 ? 255 : red < 0 ? 0 : red;
        green = green > 255 ? 255 : green < 0 ? 0 : green;
        blue = blue > 255 ? 255 : blue < 0 ? 0 : blue;
        return new Color(red, green, blue, alpha);
    }

    public static Color darkenColour(Color colour, int amount){
        int red = colour.getRed();
        int green = colour.getGreen();
        int blue = colour.getBlue();
        int alpha = colour.getAlpha();

        red -= amount;
        green -= amount;
        blue -= amount;

        red = red > 255 ? 255 : red < 0 ? 0 : red;
        green = green > 255 ? 255 : green < 0 ? 0 : green;
        blue = blue > 255 ? 255 : blue < 0 ? 0 : blue;
        return new Color(red, green, blue, alpha);
    }

    public static Color lightenColour(Color colour, int amount){
        int red = colour.getRed();
        int green = colour.getGreen();
        int blue = colour.getBlue();
        int alpha = colour.getAlpha();

        red += amount;
        green += amount;
        blue += amount;

        red = red > 255 ? 255 : red < 0 ? 0 : red;
        green = green > 255 ? 255 : green < 0 ? 0 : green;
        blue = blue > 255 ? 255 : blue < 0 ? 0 : blue;
        return new Color(red, green, blue, alpha);
    }
}
