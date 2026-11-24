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

package simbiotics.library.loader.parsers;

import org.sbml.libsbml.*;

/**
 * Created by jonny on 03/11/15.
 */
public class SBMLParser {

    public static void main(String[] args){

        try{
            System.loadLibrary("sbmlj");
            Class.forName("org.sbml.libsbml.libsbml");
        }catch(UnsatisfiedLinkError e){
            System.err.println("Error encountered while attempting to load libSBML:");
            System.err.println("Please check the value of your " + (System.getProperty("os.name").startsWith("Mac OS") ? "DYLD_LIBRARY_PATH" : "LD_LIBRARY_PATH") +
                    " environment variable and/or your" +
                    " 'java.library.path' system property (depending on" +
                    " which one you are using) to make sure it list the" +
                    " directories needed to find the " +
                    System.mapLibraryName("sbmlj") + " library file and" +
                    " libraries it depends upon (e.g., the XML parser).");
            System.exit(1);
        }catch(ClassNotFoundException e){
            System.err.println("Error: unable to load the file 'libsbmlj.jar'." +
                    " It is likely that your -classpath command line " +
                    " setting or your CLASSPATH environment variable " +
                    " do not include the file 'libsbmlj.jar'.");
            e.printStackTrace();
            System.exit(1);
        }catch(SecurityException e){
            System.err.println("Error encountered while attempting to load libSBML:");
            e.printStackTrace();
            System.err.println("Could not load the libSBML library files due to a" +
                    " security exception.\n");
            System.exit(1);
        }

        SBMLParser sbml_parser = new SBMLParser();
        try{
            sbml_parser.parseSBML("/home/jonny/test/sbml_repressilator.xml.origin");
        }catch(Exception e){

        }
    }

    public void parseSBML(String config_file){
        SBMLReader reader = new SBMLReader();
        SBMLDocument document = reader.readSBML(config_file);

        System.out.println("  filename: " + config_file);
        System.out.println("  error(s): " + document.getNumErrors());

        if(document.getNumErrors() > 0){
            document.printErrors();
            System.exit(1);
        }
    }
}
