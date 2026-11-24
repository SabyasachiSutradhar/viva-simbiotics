import matplotlib.pyplot as plt
import matplotlib.animation as animation
import subprocess
import os
import time
import pandas as pd
from kivy.clock import Clock, mainthread
from matplotlib import style
import matplotlib
from multiprocessing import Process
from collections import OrderedDict
from kivy.uix.image import Image
from kivy.app import App
from kivy.base import runTouchApp
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.checkbox import CheckBox
from kivy.properties import ObjectProperty, StringProperty
from kivy.core.window import Window
from kivy.uix.popup import Popup
from kivy.uix.textinput import TextInput
from kivy.uix.screenmanager import ScreenManager, Screen, FadeTransition
from kivy.base import EventLoop 
from kivy.uix.scrollview import ScrollView
from kivy.uix.gridlayout import GridLayout
from kivy.uix.widget import Widget
from kivy.uix.treeview import TreeView, TreeViewNode
from kivy.uix.treeview import TreeViewLabel
from kivy.uix.button import Button
from kivy.uix.floatlayout import FloatLayout
from kivy.uix.bubble import Bubble
from kivy.uix.label import Label
from kivy.config import Config
from kivy.uix.filechooser import FileChooserListView
from kivy.uix.dropdown import DropDown
from kivy.uix.actionbar import ActionButton
from kivy.graphics import Color, Rectangle
from kivy.uix.spinner import Spinner
from kivy.uix.switch import Switch
from kivy.adapters.simplelistadapter import SimpleListAdapter
from kivy.uix.listview import ListView
from kivy.adapters.listadapter import ListAdapter
from kivy.properties import ObjectProperty
from kivy.uix.listview import ListItemButton
from kivy.uix.slider import Slider
from kivy.properties import NumericProperty
from kivy.properties import ListProperty
from kivy.factory import Factory

from qWidgets import *
from qGrapher import *
from qTreeWidgets import *
from qOtherscreens import *
from qTutorial import *
from qColourManager import *
from qDescriptionManager import *
from qImageManager import *
from qSimulator import Simbiotics
from qParameterSweeper import *
from qGraphManager import *
from qWorkbenchManager import *
from qTreeManager import *
from qPopupManager import *
import qEventManager 
from qEventManager import * 

from ast import literal_eval
import subprocess
import time
import random
import os
import json
import sys
import glob
import copy
from ParameterSweepObject import ParameterSweepObject
import time, threading
import time

current_milli_time = lambda: int(round(time.time() * 1000))

from datetime import timedelta
from datetime import datetime


        
global simbiotics_library_file

import qEasybiotics

simbiotics_library_file = qEasybiotics.simbiotics_library_file

import threading
class DisplayManagerThread(object):
    """ Threading example class
    The run() method will be started and it will run in the background
    until the application exits.
    """

    def __init__(self, interval=1, display_manager=None):
        """ Constructor
        :type interval: int
        :param interval: Check interval, in seconds
        """
        self.interval = interval
        self.display_manager = display_manager

        thread = threading.Thread(target=self.run, args=())
        thread.daemon = True                            # Daemonize thread
        thread.start()    

    def run(self):
        """ Method that runs forever """
        while True:
			self.display_manager.displayInfo()
			time.sleep(self.interval)
			sys.stdout.flush()

        
class qDisplayManager(object):
	
    colour_workbench_file_time = 0
    colour_workbench_file_duration = 1000
    taken_time = False
    previous_text_input = None
    text_inputs = []
    properties = []
    selected_text_input = None
	
    def __init__(self, model_editor):
		self.model_editor = model_editor
	
    def createRenderThread(self):
		self.render_thread = DisplayManagerThread(1, self)

    def ensurePropertiesShowing(self):
		if not self.isCurrentTab("Properties"):
			self.setDisplayTab("Properties")
			
    @mainthread	
    def focusBindings(self):
		self.ensurePropertiesShowing()
		if self.selected_text_input:
			if hasattr(self.selected_text_input, "b_bindings"):
				if self.selected_text_input.b_bindings:
					values = self.selected_text_input.b_bindings.values
					index = self.selected_text_input.c_binding
					if index >= len(values):
						index = 0
					if len(values) == 0:
						return
					self.selected_text_input.text = str(values[index])
					self.selected_text_input.c_binding = index + 1
				
    @mainthread			
    def focusBindingLibrary(self):
		self.ensurePropertiesShowing()
		if self.selected_text_input:
			if hasattr(self.selected_text_input, "b_binding_library"):
				if self.selected_text_input.b_binding_library:
					self.selected_text_input.b_binding_library.trigger_action(duration=0.1)
				
    @mainthread				
    def focusPropertyValue(self):
		self.ensurePropertiesShowing()
		if self.selected_text_input:
			if hasattr(self.selected_text_input, "b_property_focus"):
				if self.selected_text_input.b_property_focus:
					self.selected_text_input.b_property_focus.trigger_action(duration=0.1)
				
    @mainthread				
    def focusTextInput(self):
		self.ensurePropertiesShowing()
		if not self.selected_text_input:
			if self.text_inputs and len(self.text_inputs) > 0:
				self.selected_text_input = self.text_inputs[0]
				self.selected_text_input.focus = True

				
    @mainthread		
    def defocus(self):
		if self.selected_text_input:
			self.selected_text_input.focus = False
		self.selected_text_input = None
	
    @mainthread		
    def defocusAndRemove(self):
		self.defocus()
		self.text_inputs = []
		self.previous_text_input = None

    def isCurrentTab(self, tab_name):
		if self.model_editor.tabbed_panel.current_tab.text == tab_name:
			return True
		return False
		
    def setDisplayTab(self, tab_name):
		tabbed_panel = self.model_editor.tabbed_panel
		for tab in tabbed_panel.tab_list:
			if tab.text  == tab_name:
				print "Set display panel tab: " + tab.text
				tabbed_panel.switch_to(tab)
					
    @mainthread					
    def scrollDisplay(self, cmd):
		tabbed_panel = self.model_editor.tabbed_panel
		tabs = tabbed_panel.tab_list
		
		current_tab = tabbed_panel.current_tab
		i = 0
		for tab in tabs:
			if tab == current_tab:
				break
			i = i + 1
		
		if cmd == "pagedown":
			i = i - 1
		if cmd == "pageup":
			i = i + 1
			
		if i < 0:
			i = 0
		if i >= len(tabs):
			i = len(tabs)-1
		
		self.current_tab = tabs[i]
		tabbed_panel.switch_to(self.current_tab)
		self.updatePropertyWindow()
				  
    def printAction(self):
		screen = self.model_editor
		if screen.last_action:
			return screen.last_action
		return "-"
		
    def printWorkbench(self):
		return self.model_editor.workbench_manager.generateFullPath()
		
    def printCopyBuffer(self):
		screen = self.model_editor
		if screen.keyboard_manager.copy_buffer:
			if screen.keyboard_manager.copy_buffer.obj:
				return screen.keyboard_manager.copy_buffer.obj.get("id")
		return "-"
		
    def printSelectedNode(self):
		screen = self.model_editor
		selected = screen.selected
		if selected:
			to_print = str(selected.text) + " ["+str(selected.path)+"]"
			return to_print
		return "-"
    
    def printCpuUsage(self):
		return self.model_editor.performance_monitor.getCpuUsage()
		
    def printMemoryUsage(self):
		return self.model_editor.performance_monitor.getMemoryUsage()
			    	
    def displayInfo(self):
		self.colourInfo()
		screen = self.model_editor
		if hasattr(screen, "info1"):
			screen.info1.text = self.printAction()
		if hasattr(screen, "info2"):
			screen.info2.text = self.printWorkbench()
		if hasattr(screen, "info3"):
			screen.info3.text = self.printSelectedNode()
		if hasattr(screen, "info4"):
			screen.info4.text = self.printCopyBuffer()
		if hasattr(screen, "info5"):
			screen.info5.text = self.printCpuUsage()
		if hasattr(screen, "info6"):
			screen.info6.text = self.printCpuUsage()

    
    def colourInfo(self):
		colour = [1, 1, 1, 1]
		screen = self.model_editor
		
		self.colourDisplayIcons()
		self.colourCtrlShift()	
				
		if hasattr(screen, "info2"):
			if self.shouldWeFinishColouringWorkbenchFile():
				screen.info2.foreground_color = [1, 1, 1, 1]
				
		if not self.model_editor.last_action:
			return
			
		
		action = screen.last_action.split(" ")[0]
		
		if action == "Copied":
			colour = [0.5, 0.5, 1, 1]
		elif action == "Pasted":
			colour = [1, 0.8, 1, 1]	
		elif action == "Saved":
			colour = [0, 1, 0, 1]	
			if not self.taken_time:
				self.colour_workbench_file_time = current_milli_time()
				self.taken_time = True
		elif action == "Deleted":
			colour = [1, 0.5, 0.75, 1]	
		elif action == "Run":
			colour = [1, 0, 0, 1]	
		elif action == "Added":
			colour = [1, 1, 0, 1]	
		elif action == "Stopped":
			colour = [0.85, 0, 0.6, 0.75]	
		elif action == "No":
			colour = [0.75, 0.75, 1.0, 0.9]	

		if self.taken_time and not self.shouldWeFinishColouringWorkbenchFile():
			if hasattr(screen, "info2"):
				screen.info2.foreground_color = [0, 1, 0, 1]
				self.stop_colouring = True
		screen.info1.foreground_color = colour
		
    
    def shouldWeFinishColouringWorkbenchFile(self):
		return current_milli_time() > (self.colour_workbench_file_time + self.colour_workbench_file_duration)
	
    def colourDisplayIcons(self):
		if not hasattr(self.model_editor, "tabbed_panel"):
			return
		if self.model_editor.tabbed_panel.current_tab.text == "Description":
			self.model_editor.description.foreground_color = [1, 0.94, 0.93, 1]
			self.model_editor.properties.foreground_color = [0.4, 0.4, 0.4, 0.75]
			self.model_editor.edit.foreground_color = [0.4, 0.4, 0.4, 0.75]
		if self.model_editor.tabbed_panel.current_tab.text == "Properties":
			self.model_editor.description.foreground_color = [0.4, 0.4, 0.4, 0.75]
			self.model_editor.properties.foreground_color = [1, 0.94, 0.93, 1]
			self.model_editor.edit.foreground_color = [0.4, 0.4, 0.4, 0.75]
		if self.model_editor.tabbed_panel.current_tab.text == "Edit":
			self.model_editor.description.foreground_color = [0.4, 0.4, 0.4, 0.75]
			self.model_editor.properties.foreground_color = [0.4, 0.4, 0.4, 0.75]
			self.model_editor.edit.foreground_color = [1, 0.94, 0.93, 1]
				
    def	colourCtrlShift(self):
		on = [1, 1, 1, 1]
		off = [0.75, 0.75, 0.75, 0.75]
		
		screen = self.model_editor
		
		## CTRL
		if hasattr(screen, "ctrl"):
			if screen.keyboard_manager.holding_ctrl:
				screen.ctrl.foreground_color = on
			else:
				screen.ctrl.foreground_color = off
		
		## ALT
		if hasattr(screen, "alt"):
			if screen.keyboard_manager.holding_alt:
				screen.alt.foreground_color = on
			else:
				screen.alt.foreground_color = off
		
		## SHIFT
		if hasattr(screen, "shift"):
			if screen.keyboard_manager.have_shift:
				screen.shift.foreground_color = on
			else:
				screen.shift.foreground_color = off
		## RSHIFT
		if hasattr(screen, "rshift"):
			if screen.keyboard_manager.holding_rshift:
				screen.rshift.foreground_color = on
			else:
				screen.rshift.foreground_color = off
				
    def highlightInterfaceFor(self, task, duration=1, remove_previous_highlight=True):
		self.highlightInterface(task, remove_previous_highlight)
		
		data = {}
		data["conditions"] = "time_passed("+str(duration)+")"
		data["actions"] = "removehighlight()"
		data["birth_time"] = int(round(time.time() * 1000))
		qEventManager.postEvent(Event("delayed_close_highlight", "trigger", "close_highlight", data))
	
    @mainthread		
    def highlightInterface(self, task, remove_previous_highlight=True):
		app = App.get_running_app()
		
		screen = self.model_editor
		
		if remove_previous_highlight:
			self.removeHighlight()
			
		if task == "filebar":
			screen.highlight = LineRectangle(size_hint=(None, None), pos_hint_x=None, pos_hint_y=None, size=(screen.width*0.98, screen.height*0.035), pos=(2, screen.height*0.96))
		if task == "config_editor":
			screen.highlight = LineRectangle(size_hint=(None, None), pos_hint_x=None, pos_hint_y=None, size=(screen.width*(app.config_ratio*1.1), screen.height*0.83), pos=(2, 200))
		if task == "model_editor":
			screen.highlight = LineRectangle(size_hint=(None, None), pos_hint_x=None, pos_hint_y=None, size=(screen.width*(app.model_ratio*1.1), screen.height*0.83), pos=(screen.width*(app.config_ratio*0.9), 200))
		if task == "display_panel":
			screen.highlight = LineRectangle(size_hint=(None, None), pos_hint_x=None, pos_hint_y=None, size=(screen.width*(app.display_ratio), screen.height*0.83), pos=(screen.width*(app.config_ratio+app.model_ratio*0.9), 200))
		if task == "button_panel":
			screen.highlight = LineRectangle(size_hint=(None, None), pos_hint_x=None, pos_hint_y=None, size=(screen.width*(app.display_ratio*0.7), screen.height*0.1), pos=(screen.width*(app.config_ratio+app.model_ratio*1.65), 50))
		if task == "info_display":
			screen.highlight = LineRectangle(size_hint=(None, None), pos_hint_x=None, pos_hint_y=None, size=(screen.width*0.98, screen.height*0.05), pos=(2, 2))
			
		if not screen.highlight:
			return
		
		screen.add_widget(screen.highlight)
	
    @mainthread	
    def removeHighlight(self):
		if self.model_editor.highlight:
			self.model_editor.remove_widget(self.model_editor.highlight)
			self.model_editor.highlight = None
		
    @mainthread
    def clearDisplayPanel(self):
		self.clearDescriptionWindow()
		self.clearPropertyWindow()
		self.clearEditWindow()
		
    def clearDescriptionWindow(self):
		self.model_editor.description_grid.clear_widgets()
		self.model_editor.description_image = self.model_editor.image_manager.getImage("default")
		
    def clearPropertyWindow(self):
		self.text_inputs = []
		self.properties = []
		self.model_editor.property_grid.clear_widgets()
		
    def clearEditWindow(self):
		self.text_inputs = []
		self.properties = []
		self.model_editor.property_grid.clear_widgets()
							
    @mainthread			
    def updateDescriptionWindow(self, module_id, resolve_name=True, show_title=True, full_path=""):
			
		if resolve_name:
			module_name = self.model_editor.module_names.get(module_id)
		else:
			module_name = module_id
			
		if not module_name:
			if not module_id == self.model_editor.model_file and not module_id == self.model_editor.config_file:
				module_name = self.model_editor.resolveModuleTypeName(full_path, module_id)
	
		description = None
		
		# if clicked on model root node
		if module_id == self.model_editor.model_file:
			module_name = "Model specification"
			description = self.model_editor.description_manager.getDescription("model")
		
		# if clicked on config root node
		if module_id == self.model_editor.config_file:
			module_name = "Configuration"
			description = self.model_editor.description_manager.getDescription("config")
			
		if not module_name:
			return
		
		if not description:	
			description = self.model_editor.description_manager.getDescription(module_name)
		
		if not description:
			module_name = self.model_editor.useModuleIdClippedAsName(full_path, module_id)
			description = self.model_editor.description_manager.getDescription(module_name)
			
			if not description:
				module_tokens = module_id.split("_")
				module_name = ""
				for j in range(len(module_tokens)-1):
					module_name += module_tokens[j]
				description = self.model_editor.description_manager.getDescription(module_name)
			
		self.clearDescriptionWindow()
		self.model_editor.description_grid.cols = 1
        
		if not description:
			return
			
		app = App.get_running_app()
		if show_title:
			self.model_editor.description_grid.add_widget(Label(text=module_name.title().replace("_", " "), font_size=app.fontsize("subheading_font_size"), color=[1.0, 0.8, 0.8, 0.8]))
			self.model_editor.description_grid.add_widget(Label(text="id: "+module_id, font_size=app.fontsize("subsubheading_font_size"), color=[0.8, 0.8, 1.0, 0.8]))
		else:
			self.model_editor.description_grid.add_widget(Label(text=module_name.title().replace("_", " "), font_size=app.fontsize("subheading_font_size"), color=[0.8, 0.8, 1.0, 0.8]))
		self.model_editor.description_grid.add_widget(HSeparator())
		if description:
			display_label = DisplayLabel(text=description, font_size=app.fontsize("label_font_size"), color=app.main_text_colour)
			display_label.color = 0.85, 0.85, 0.85, 0.8
			display_label.pos_hint = (1, 0.7)
			display_label.size_hint = (1,  None)
			display_label.height = 400
			self.model_editor.description_grid.add_widget(display_label)
			#details = self.description_manager.getDetailed(module_name)
			module_info = module_name, module_id
		#	button = Button(background_color=[0.35, 0.29, 0.41, 0.75], font_size=app.fontsize("button_font_size"), text="See more info", on_press=lambda a: self.model_editor.open_popup("view_more_info", module_info))
		#	button.color = 1, 1, 1, 1
		#	button.pos_hint = (None, None)
		#	button.size_hint = (None, None)
		#	button.width = 150
		#	button.height = 50

			new_grid = GridLayout()
			new_grid.size_hint = (None, 1)
			new_grid.width = 100
			
			new_grid.cols = 3
			inner_label = Label()
			inner_label.size_hint = (None, None)
			inner_label.width = new_grid.width
			inner_label.height = 50
			new_grid.add_widget(inner_label)
		#	new_grid.add_widget(button)
			
			self.model_editor.description_grid.add_widget(TransparentLabel())
			self.model_editor.description_grid.add_widget(new_grid)
			self.model_editor.description_image = self.model_editor.image_manager.getImage(module_name.replace(" ","_").lower(), module_name)
			if not os.path.isfile(self.model_editor.description_image):
				self.model_editor.description_image = self.model_editor.image_manager.getImage("default")
				
    @mainthread	
    def updatePropertyWindow(self):
		
        self.displayInfo()
        self.clearPropertyWindow()
        
        self.text_inputs = []
        self.properties = []
        self.previous_text_input = None
        self.selected_text_input = None
		
		# if a library window is showing then don't update the property panel
        if qUtility.isLibraryShowing(self.model_editor):
			return
		
        self.model_editor.property_grid.cols = 2
			
		# if there's no item selected (tree node) then don't update
        if self.model_editor.selected == None:
			return
			
		# get the relevant information from the selected tree node
        path = str(self.model_editor.selected.path)
        value = str(self.model_editor.selected.value)
        text = str(self.model_editor.selected.text)

        # only show the title if this is a root node (world, behaviours, morphologies etc...)
        show_title = text not in self.model_editor.valid_modules
        
        if text == self.model_editor.model_file:
			self.updateDescriptionWindow(text, False, show_title, path)
        elif text == self.model_editor.config_file:
			self.updateDescriptionWindow(text, False, show_title, path)
        elif path.split("/")[len(path.split("/"))-2] == self.model_editor.config_file:
			self.updateDescriptionWindow(text, False, show_title, path)
        else:
			self.updateDescriptionWindow(text, show_title, show_title, path)
			
        full_path = path+text
        
        try:
            retrieved_data = self.model_editor.tree_manager.getEntryFrom(full_path, self.model_editor.master_tree)
            retrieved_data = retrieved_data.get('data')
        except:
			retrieved_data = None
		
        if text == self.model_editor.model_file or text == self.model_editor.config_file:
			return
				
        if retrieved_data:
			self.populatePropertyWindow(self.model_editor.property_grid, text, retrieved_data, full_path)


    def longestStringLengthInPropertyData(self, property_data):
		longest_string = 15

		if isinstance(property_data, bool) or isinstance(property_data, float) or isinstance(property_data, int) or isinstance(property_data, list):
			return longest_string
		
		if len(property_data) > longest_string:
			longest_string = len(property_data)
		
		return longest_string
			
			
	##~ POPULATE THE PROPERTY WINDOW
    @mainthread
    def populatePropertyWindow(self, grid, module_id, property_data, full_path, clear_widgets=True, read_only="None"):
		self.clearPropertyWindow()
		self.current_id = module_id
		
		if isinstance(property_data, float):
			return
		if isinstance(property_data, bool):
			return	
		if isinstance(property_data, int):
			return
		if len(property_data) == 0:
			if self.model_editor.current_popup:
				if hasattr(self.model_editor.current_popup, "the_display_label"):
					self.model_editor.current_popup.the_display_label.opacity = 0
			
		grid.row_force_default = True
		grid.row_default_height = 30
		if clear_widgets:
			grid.clear_widgets()

		longest_string = self.longestStringLengthInPropertyData(property_data)
		
		if isinstance(property_data, list):
			for data in property_data:
				if not self.model_editor.selected:
					print "PopulatingPropertyWindow error ! Can not find the selected node"
					return
				if self.model_editor.selected.text == "Model" or self.model_editor.selected.text == "Config":
					self.displayChildrenAsPropertyList(grid, module_id, property_data, full_path, longest_string)
					return
				self.unwrapAndAddToPropertyWindow(grid, module_id, data, full_path, longest_string, read_only)
		else:
			self.addToPropertyWindow(grid, module_id, property_data, full_path, longest_string, read_only)
	
    @mainthread
    def displayChildrenAsPropertyList(self, grid, module_id, data, full_path, longest_string):
		grid.row_force_default = False
		grid.cols = 1
		grid.height = grid.minimum_height
		#grid.row_default_height = App.get_running_app().root.height
		
		children = []
		for child in data:
			children.append(child.get('id'))
		
		grid.add_widget(Label(text=module_id, font_size=App.get_running_app().fontsize("label_font_size"), color=(0.7, 0.7, 0.76, 0.8), size_hint_y=None, height=20))
		simple_list_adapter = SimpleListAdapter(data=children, cls=Label, size_hint_y=None, height=600)
		list_view = ListView(adapter=simple_list_adapter, size_hint_y=None, height=600)

		#grid.add_widget(Spinner(text="...", values=children))
		grid.add_widget(list_view)
	
		
    def unwrapData(self, data):
		if not isinstance(data, dict):
			print "UnwrapData error ! The data object is not a dictionary"
			return None, data
		return data['id'], data['data']
			
			    
    def unwrapAndAddToPropertyWindow(self, grid, module_id, data, full_path, longest_string, read_only):
		unwrapped_id, unwrapped_data = self.unwrapData(data)
		if not unwrapped_id:
			unwrapped_id = module_id
			
		full_path = full_path+"/"+unwrapped_id
		self.addToPropertyWindow(grid, unwrapped_id, unwrapped_data, full_path, longest_string, read_only)
		
    @mainthread	
    def addToPropertyWindow(self, grid, module_id, data, full_path, longest_string, read_only):
		if module_id in self.properties:
			return
		icon = self.resolvePropertyIcon(module_id, data, full_path, grid, read_only)
		width = longest_string * 10	
		self.properties.append(module_id)
		#if icon:
		#	icon.size_hint = (1, 1)
		#	grid.add_widget(CustLabel(text=module_id, font_size=App.get_running_app().fontsize("property_font_size"), size_hint_x=None, width=width))
		#	grid.add_widget(icon)
			
	
    @mainthread			
    def resolvePropertyIcon(self, property_id, data, full_path, grid, override_read_only="None"):	
		app = App.get_running_app()
		grid.row_force_default=True
		grid.row_default_height=app.property_row_height
		
		module_id = full_path.split("/")[-2]
		
		if module_id == "constants":
			return None
		
		text_input = None	
		switch = None	
				
		# ensures that fast toggling between selections doesn't render properties from other modules
		if self.model_editor.selected:
			if not self.model_editor.selected.text in full_path:
				return
			
		if isinstance(data, bool):
			if data:
				state = "down"
			else:
				state = "normal"
			#switch = MyToggleButton(text='On', group='toggles', state=state, background_color=[0.6, 0.65, 0.75, 0.75])
			#switch.bind(on_touch_down=switch.editPropertyTouch)
			#switch.target = full_path
			switch = MySwitch(active=data)
			switch.target = full_path
			switch.bind(active=self.model_editor.editProperty)
			inner_grid = GridLayout()
			inner_grid.cols = 3
			inner_grid.add_widget(TransparentLabel())	
			inner_grid.add_widget(switch)	
			inner_grid.add_widget(TransparentLabel())	
			
			grid.add_widget(CustLabel(text=property_id, font_size=app.fontsize("property_font_size")))
			grid.add_widget(inner_grid)
			#return switch
		elif isinstance(data, basestring):
			text_input = MyTextInput(text=str(data), write_tab=False, font_size=app.fontsize("property_font_size"), multiline=False)
			text_input.initialise(property_id)
			text_input.target = full_path
			text_input.bind(text = self.model_editor.editPropertyChecked)
			text_input.the_type = self.model_editor.getType(property_id)
			text_input.the_parent = property_id
			
			read_only = False
			
			#if property_id in self.model_editor.types:
			#	return None
				
			grid.add_widget(CustLabel(text=property_id, font_size=app.fontsize("property_font_size")))
			
			has_bindings = False
			has_builder = False
			browse_button = False
			builder_items = None
			concat = False
			lenient = False
			new_module_button = True
			potential_bindings = []
			property_id_original = property_id
				
			if property_id == "id":
				
				clipper = 0
				if full_path.split("/")[len(full_path.split("/"))-2] == "equations":
					clipper = 2
				elif full_path.split("/")[len(full_path.split("/"))-3] == "equations":
					clipper = 3
				module = self.model_editor.tree_manager.getEntryDataFrom("/".join(full_path.split("/")[:-clipper]), self.model_editor.master_tree)
		
				if module:
					for some_data in module:
						if some_data.get("id") == "behaviour_type":
							if some_data.get("data") == "differential_equations":
								has_bindings = True
								new_module_button = False
								full_path = "/".join(full_path.split("/")[:-clipper])
								potential_bindings = self.model_editor.tree_manager.getEntryDataFrom(full_path+"/species_list", self.model_editor.master_tree)					
			
			## IF THE PROPERTY IS 'SITES'	
			if self.model_editor.parents.get(property_id) == "sites":
				has_bindings = False
				new_module_button = False
				
			## IF THE PROPERTY IS 'CONDITIONS' or 'ACTIONS'
			if property_id == "sbml_file" or property_id == "image_file":
				new_module_button = False
				browse_button = True
				lenient = True
			if property_id == "conditions":
				#has_builder = True
				has_bindings = True
				property_id = "condition_id"
				concat = True
				lenient = True
			elif property_id == "the_actions" or property_id == "actions":
				#has_builder = True
				has_bindings = True
				property_id = "action_id"
				concat = True	
			elif property_id == "operator":
				#has_builder = True
				has_bindings = True
				concat = False	
				new_module_button = False
				potential_bindings = self.model_editor.valid_operators
			elif property_id == "relation":
				#has_builder = True
				has_bindings = True
				concat = False	
				new_module_button = False
				potential_bindings = self.model_editor.valid_relations
			elif property_id == "transition":
				#has_builder = True
				has_bindings = True
				concat = False	
				new_module_button = False
				is_lenient = True
				potential_bindings = self.model_editor.valid_transitions
			elif property_id == "axis":
				#has_builder = True
				has_bindings = True
				concat = False	
				new_module_button = False
				potential_bindings = "X,Y,Z"
			elif property_id == "axis_face":
				#has_builder = True
				has_bindings = True
				concat = False	
				new_module_button = False
				potential_bindings = "MIN,MAX"
			elif property_id == "lhs" or property_id == "rhs":
				#has_builder = True
				has_bindings = True
				new_module_button = False
				concat = False	
				potential_bindings = self.model_editor.static_properties
				chemicals = self.model_editor.getAllPotentialBindings("chemical_id")
				for chemical in chemicals:
					potential_bindings += ", "+chemical
				states = self.model_editor.getAllPotentialBindings("state_id")
				for state in states:
					potential_bindings += ", "+state
				
			## IF THE PROPERTY IS A MODULE TYPE
			if property_id in self.model_editor.types:
				is_nested = False
				tokens = full_path.split("/")

				for i in range(len(tokens)-1):
					if tokens[i] == self.model_editor.types.get(property_id):
						has_bindings = False
						text_input.default_colour = [0.5, 0.7, 0.9, 1.0]
						read_only = True
				
					
			## IF THE PROPERTY IS THE MODULE ID	
			elif property_id in self.model_editor.parents:
				is_nested = False
				
				has_bindings = True
				
				tokens = full_path.split("/")
			
				for i in range(len(tokens)-1):
					if tokens[i] == self.model_editor.parents.get(property_id):
						if property_id_original == "conditions" or property_id_original == "the_actions" or property_id_original == "actions":
							break
						
						text_input.default_colour = [0.72, 0.7, 0.82, 1.0]
						has_bindings = False
						read_only = True
						app = App.get_running_app()
						the_current_popup = app.root.get_screen("model_edit").current_popup
						
						## IF WE'RE CREATING A NEW MODULE THEN SET THE PROPERTY ID TO BE EDITABLE
						if the_current_popup:
							if hasattr(the_current_popup, "popup_id"):
								if the_current_popup.popup_id == "add_module_popup":
									read_only = False
					
			if override_read_only == "None":
				text_input.readonly = read_only
			else:
				text_input.readonly = override_read_only
			spinner = None
			
			## CHECK IF THERE ARE NO BINDINGS 
			inner_grid = GridLayout()
			if not has_bindings:
				if has_builder:
					inner_grid.cols = 3
					inner_grid.add_widget(text_input)
					builder_info = {}
					builder_info["id"] = property_id
					builder_info["items"] = builder_items
					button = Button(text="?", size_hint_x=None, width=60, font_size=app.fontsize("property_font_size"), on_press=lambda a: self.model_editor.open_popup("builder", builder_info), background_color=[0.6, 0.58, 0.65, 0.75])
					inner_grid.add_widget(button)
				elif browse_button:
					inner_grid.cols = 3
					inner_grid.add_widget(text_input)
					builder_info = {}
					builder_info["id"] = property_id
					builder_info["items"] = builder_items
					button = Button(text="browse", size_hint_x=None, width=75, font_size=app.fontsize("property_font_size"), on_press=lambda a: app.root.get_screen("model_edit").browse_files(text_input) , background_color=[0.6, 0.58, 0.65, 0.75])
					inner_grid.add_widget(button)
				else:
					inner_grid.cols = 2
					inner_grid.add_widget(text_input)
			else:
				list_display = []
				if len(potential_bindings) > 0:
					tokens = potential_bindings.split(",")
					for token in tokens:
						if not token:
							continue
						if token.isspace():
							continue
						list_display.append(token.replace(" ", ""))
				else:
					list_display = self.model_editor.getAllPotentialBindings(property_id, module_id)
				
				text_input.potential_bind_list = list_display
				inner_grid.cols = 4
				inner_grid.add_widget(text_input)
				spinner = SpinnerWithTarget(text="...", font_size=app.fontsize("property_font_size"), values=list_display, background_color=[0.6, 0.58, 0.65, 0.75])				
				spinner.background_color = 0.55, 0.55, 0.87, 1.0
				spinner.option_cls = Factory.get("MySpinnerOption")
				if concat:
					spinner.bind(text=self.model_editor.spinnerSelectionConcat)
				else:
					spinner.bind(text=self.model_editor.spinnerSelection)
					inner_grid.cols = 5
				spinner.target = text_input
				text_input.is_concatted = concat
				text_input.is_lenient = lenient
				text_input.b_bindings = spinner
				
				inner_grid.add_widget(spinner)
				
				#if not concat:
				#	inner_grid.add_widget(Button(size_hint_x=None, width=60, text="o", font_size=app.fontsize("button_font_size"),on_press=lambda a: self.model_editor.addModuleShortcut(property_id, self.model_editor.parents.get(property_id), full_path), background_color=[0.6, 0.58, 0.65, 0.75]))
						
				if new_module_button:
					add_module_button = True
					if self.model_editor.current_popup:
						if hasattr(self.model_editor.current_popup, "popup_id"):
							if self.model_editor.current_popup.popup_id == "add_module_popup":
								add_module_button = False
					if add_module_button:
						add_button = Button(size_hint_x=None, width=60, text="+", font_size=app.fontsize("button_font_size"),on_press=lambda a: self.model_editor.addModuleShortcut(property_id, self.model_editor.parents.get(property_id), full_path), background_color=[0.6, 0.58, 0.65, 0.75])
						text_input.b_binding_library = add_button
						inner_grid.add_widget(add_button)
			
			self.model_editor.editPropertyChecked(text_input, data)

			info = {}
			info["id"] = property_id
			info["data"] = str(data)
			info["has_bindings"] = has_bindings
			info["full_path"] = full_path
			info["unfocussed_text_input"] = text_input
			info["focussed_text_input"] = text_input
			info["spinner"] = spinner
			info["read_only"] = read_only
			info["concat"] = concat
			property_focus_button = Button(text="^", font_size=app.fontsize("property_font_size"), on_press=lambda a: self.model_editor.open_popup("focus_property", info), size_hint_x=None, width=60, background_color=[0.6, 0.58, 0.65, 0.75])
			inner_grid.add_widget(property_focus_button)
			text_input.b_property_focus = property_focus_button
			grid.add_widget(inner_grid)
				
					
				
		elif isinstance(data, float) or isinstance(data, int):
			text_input = MyTextInput(text=str(data), write_tab=False, font_size=app.fontsize("property_font_size"), multiline=False)
			text_input.initialise(property_id)
			text_input.target = full_path
			text_input.the_type = self.model_editor.getType(property_id)
			text_input.the_parent = property_id
			text_input.bind(text=self.model_editor.editPropertyChecked)
			
			if property_id == "time_step":
				the_time_step = self.model_editor.tree_manager.getEntryDataFrom("constants/TIME_STEP", self.model_editor.model_tree)
				text_input.text = str(the_time_step)
			
			self.model_editor.editPropertyChecked(text_input, data)

			inner_grid = GridLayout()
			inner_grid.cols = 2
			inner_grid.add_widget(text_input)	
			info = {}
			info["id"] = property_id
			info["data"] = str(data)
			info["full_path"] = full_path
			info["unfocussed_text_input"] = text_input
			inner_grid.add_widget(Button(text="^", on_press=lambda a: self.model_editor.open_popup("focus_property", info), font_size=app.fontsize("property_font_size"), size_hint_x=None, width=60, background_color=[0.6, 0.58, 0.65, 0.75]))
			grid.add_widget(CustLabel(text=property_id, font_size=app.fontsize("property_font_size")))
			grid.add_widget(inner_grid)
		elif isinstance(data, list):	
			return
			if property_id not in self.model_editor.structures.keys() and property_id not in self.model_editor.valid_modules:
				return
					
			#if self.model_editor.current_popup:
			#	if hasattr(self.model_editor.current_popup, "popup_id"):
			#		if self.model_editor.current_popup.popup_id == "add_module_popup":
			#			grid.add_widget(TransparentLabel(size_hint_y=None, height=20))
			#			grid.add_widget(TransparentLabel(size_hint_y=None, height=20))
						
			grid.add_widget(CustLabel(text=property_id, font_size=app.fontsize("property_font_size")))

			list_display = []
			for an_entry in data:
				if isinstance(an_entry,float) or isinstance(an_entry, int) or isinstance(an_entry, basestring):
					return None
				#list_display.append(an_entry.get('id'))
			grid.add_widget(Spinner(text="Attach by right-clicking '"+property_id+"' in Model view", font_size=app.fontsize("property_font_size"), values=list_display, background_color=[0.6, 0.58, 0.65, 0.75]))
		
		if text_input:
			text_input.write_tab = False
			if len(self.text_inputs) == 0:
				self.first_text_input = text_input
			self.text_inputs.append(text_input)
			if self.previous_text_input:
				self.previous_text_input.setNext(text_input)
			self.previous_text_input = text_input
			
			if not len(self.text_inputs) == 0:
				if not self.first_text_input:
					self.first_text_input = text_input
					return
				text_input.next = self.first_text_input
		#if switch:
		#	if len(self.text_inputs) == 0:
		#		self.first_text_input = switch
		#	self.text_inputs.append(switch)
		#	if self.previous_text_input:
		#		self.previous_text_input.setNext(switch)
		#	self.previous_text_input = switch
		#	
		#	if not len(self.text_inputs) == 0:
		#		switch.next = self.first_text_input
			
    def colourArrayTextInput(self, instance, value):
		if str(value[0]) != "[" or str(value[len(value)-1]) != "]":
			instance.background_color = [1.0, 0.3, 0.3, 0.8]
			instance.foreground_color = [0.0, 0.0, 0.0, 0.5]
		else:
			instance.background_color = [1.0, 1.0, 1.0, 1.0]
			instance.foreground_color = [0.0, 0.0, 0.0, 1.0]
						
    def colourNumericalTextInput(self, instance, value):		
		if not self.model_editor.isANumber(value):
			instance.background_color = [1.0, 0.3, 0.3, 0.8]
			instance.foreground_color = [0.0, 0.0, 0.0, 0.5]
		else:
			instance.background_color = [1.0, 1.0, 1.0, 1.0]
			instance.foreground_color = [0.0, 0.0, 0.0, 1.0]
			
    def colourNumericalIntegerTextInput(self, instance, value):		
		if not self.model_editor.isAnInteger(value):
			instance.background_color = [1.0, 0.3, 0.3, 0.8]
			instance.foreground_color = [0.0, 0.0, 0.0, 0.5]
		else:
			instance.background_color = [1.0, 1.0, 1.0, 1.0]
			instance.foreground_color = [0.0, 0.0, 0.0, 1.0]
		
    def colourTextInputsSymbols(self, instance, value):
		invalid_symbols = ["/",'"',"'"]
		key = instance.target.split("/")[len(instance.target.split("/"))-1]
		if not instance.is_concatted:
			if (not key == "species_list") and (not key == "parameters") and (not key == "equation") and (not key == "surface_structures"):
				invalid_symbols.append(" ")
			if key == "equation":
				invalid_symbols.remove("/")
			if key == "surface_structures":
				invalid_symbols.append(",")
				invalid_symbols.append(".")
			if "file" in key or "_dir" in key:
				invalid_symbols.remove("/")

		if not self.checkFormatting(key, value) or any(x in value for x in invalid_symbols):
			instance.background_color = [1.0, 0.3, 0.3, 0.8]
			instance.foreground_color = [0.0, 0.0, 0.0, 0.5]	
		else:	
			instance.background_color = instance.default_colour
			instance.foreground_color = [0.0, 0.0, 0.0, 1.0]
				
    def checkFormatting(self, key, value):
		
		if key == "species_list":
			tokens = value.split(",")
			for token in tokens:
				if self.model_editor.isANumber(token.replace(" ", "")):
					return False
			return True
		if key == "parameters":
			if len(value) == 0:
				return True
				
			tokens = value.split(",")
			for token in tokens:
				if len(token) == 0:
					return True
				subtokens = token.split("=")
				if not len(subtokens) == 2:
					return False
				if self.model_editor.isANumber(subtokens[0].replace(" ", "")):
					return False
				if not self.model_editor.isANumber(subtokens[1].replace(" ", "")):
					return False
		return True
			
    def colourTextInputsWithBindings(self, instance, value):
			
		## if there's no binding list, colour it normal
		if instance.potential_bind_list == None:
			self.colourTextInputsSymbols(instance, value)
			return
					
		## if there is a binding list but there's no potential bindings defined, highlight red
		if len(instance.potential_bind_list) == 0:
			if not instance.is_lenient:
				if len(value) > 0:
					instance.background_color = [1.0, 0.3, 0.3, 0.8]
					instance.foreground_color = [0.0, 0.0, 0.0, 0.5]
					return
						
		## if there are bindings, highlight red if the value isn't a potential binding
		else:
			found = False
			
			if not instance.is_lenient:
				for potential in instance.potential_bind_list:
					if potential.replace(" ", "") == value.replace(" ", ""):
						found = True
				
				if instance.is_concatted:
					values = value.split(" AND ")
					found = True
					for a_value in values:
						found_a_value = False
						for potential in instance.potential_bind_list:
							if potential.replace(" ", "") == a_value.replace(" ", ""):
								found_a_value = True
								break
						if not found_a_value:
							found = False
							if instance.the_parent == "lhs" or instance.the_parent == "rhs":
								if self.model_editor.isANumber(a_value):
									found = True
							if not found:	
								break
							
				if not found:
					if instance.the_parent == "lhs" or instance.the_parent == "rhs":
						if self.model_editor.isANumber(value):
							found = True
					if not found:
						instance.background_color = [1.0, 0.3, 0.3, 0.8]
						instance.foreground_color = [0.0, 0.0, 0.0, 0.5]
						return
				
			self.colourTextInputsSymbols(instance, value)
	
    @mainthread		
    def populateNewModuleWindow(self, treenode, popup, the_key):
		self.current_id = the_key
		full_path = treenode.path+the_key
		read_only = "None"
		
		if not hasattr(popup, "property_grid"):
			print "PopulatingNewModuleWindow error! The current popup doesn't have a property grid"
			self.model_editor.closePopup()
			return
		grid = popup.property_grid
		
		## resolve the module data for the template
		the_template = self.model_editor.resolveModuleData(full_path)
		
		## if there's no module data in the template, then it must be a custom (saved) module being loaded
		if not the_template:
			tree_manager = self.model_editor.tree_manager
			library_tree = qUtility.getLibraryTree()
			saved_path = "saved/"+the_key+"/"
			
			definition_type = tree_manager.getEntryFrom(saved_path+"definition_type", library_tree)
			the_template = tree_manager.getEntryFrom(saved_path+"module_data", library_tree)
			dependencies = tree_manager.getEntryFrom(saved_path+"dependencies", library_tree)

			if not the_template:
				print "PopulatingNewModuleWindow error! The retrieved template is null"
				return
			
			dependency_list = ""	
			for dependency in dependencies.get('data'):
				name = tree_manager.getEntryDataFrom("name", dependency)
				dependency_list = dependency_list + str(name) + ", "
			dependency_list = dependency_list[:-2]
			
			add_dependencies = True
			for item in the_template.get("data"):
				if item.get("id") == "dependencies":
					add_dependencies = False
					break
					
			if add_dependencies:	
				the_template["data"].append({"id":"dependencies", "data":dependency_list})
				self.model_editor.setLoadingSavedModule(definition_type, dependencies, the_template)
			read_only = True
		else:
			self.model_editor.setLoadingSavedModule(None, None, None)
				
		data = the_template.get('data')
		copied_data = copy.deepcopy(data)
		self.model_editor.current_template = copied_data
		
		## set the default module id (to the class name + integer counter)
		n = 0
		name_check_path = self.model_editor.model_file + "/" + treenode.path
		name_check_path = name_check_path[:-1]
		while self.model_editor.tree_manager.alreadyExistsIn(the_key, name_check_path, self.model_editor.master_tree):
			stripped_name = ""
			if "_" in the_key:
				name_tokens = the_key.split("_")
				if len(name_tokens) > 1:
					for i in range(len(name_tokens)):
						if name_tokens[i].isdigit():
							break
						stripped_name += name_tokens[i] +"_"
				else:
					stripped_name = name_tokens[0]+"_"
				the_key = stripped_name
			if not the_key.endswith("_"):
				the_key = the_key+"_"
			the_key = the_key+str(n)
			n += 1
		
		toks = treenode.path.split("/")
		id_target = toks[len(toks)-1]
		index = len(id_target.split("_")) - 1
		if index < 0:
			index = 0
			
		
		the_parent_id = treenode.path.split("/")[len(treenode.path.split("/"))-2]
		if the_parent_id in self.model_editor.id_map:
			id_target = self.model_editor.id_map.get(the_parent_id)
		else:
			id_target = the_key[:-2]
			
		id_target = id_target.split("_")[index]
		for a_property in self.model_editor.current_template:
			if "_id" in a_property.get("id"):
				if id_target in a_property.get("id"):
					a_property["data"] = the_key
					break
			
		if not read_only == "None":
			self.populatePropertyWindow(grid, the_key, copied_data, full_path, True, read_only)
		else:
			self.populatePropertyWindow(grid, the_key, copied_data, full_path, True)


