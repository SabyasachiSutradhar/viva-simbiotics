from kivy.uix.widget import Widget
from kivy.graphics import Rectangle, Color
from kivy.uix.label import Label


class qColourScheme(object):
	
	def __init__(self, panel_bg_colour=[], button_bg_colour=[], button_text_colour=[]):
		self.colours = {}
		self.addColour("panel_bg", panel_bg_colour)
		self.addColour("button_bg", button_bg_colour)
		self.addColour("button_text", button_text_colour)
		
	def addColour(self, id, colour):
		self.colours[id] = colour
		
	def getColour(self, id):
		return self.colours.get(id)
		

class DarkScheme(qColourScheme):
	
	def __init__(self):
		qColourScheme.__init__(self)
		self.addColour("panel_bg", [0.06, 0.06, 0.095, 1.0])
		self.addColour("button_bg", [0.45, 0.45, 0.52, 0.7])
		self.addColour("button_text", [0.9, 0.9, 0.9, 1.0])
		self.addColour("tree_label_bg", [0.2, 0.2, 0.4, 1.0])
		self.addColour("tree_label_text", [1.0, 1.0, 1.0, 1.0])
		
class LightScheme(qColourScheme):
	
	def __init__(self):
		qColourScheme.__init__(self)
		self.addColour("panel_bg", [1.0, 1.0, 1.0, 1.0])
		self.addColour("button_bg", [1.0, 1.0, 1.0, 1.0])
		self.addColour("button_text", [0.0, 0.0, 0.0, 1.0])
		self.addColour("tree_label_bg", [1.0, 1.0, 1.0, 0.0])
		self.addColour("tree_label_text", [0.0, 0.0, 0.0, 1.0])
				
class qColourManager(object):
	
	def __init__(self, simbiotics=None):
		self.textinputs = []
		self.panels = []
		self.buttons = []
		self.tree_labels = []
		self.colour_schemes = {}
		self.colour_schemes['dark'] = DarkScheme()
		self.setColourScheme('dark')
		if simbiotics:
			self.simbiotics = simbiotics

	def loadDefault(self):
		self.addColourScheme('light', LightScheme())
		self.addColourScheme('matrix', qColourScheme([0.2, 0.5, 0.3, 0.6], [0.25, 0.3, 0.35, 0.6], [1.0, 1.0, 1.0, 1.0]))

		
	## COLOUR MANAGING
	
	def setColourScheme(self, scheme_id):
		self.current_scheme_id = scheme_id
		self.loadScheme(self.colour_schemes[scheme_id])
		
	def loadScheme(self, scheme):
		for panel in self.panels:
			panel.color = scheme.getColour("panel_bg")
			panel.bg_color = scheme.getColour("panel_bg")
			panel.background_color = scheme.getColour("panel_bg")
			with panel.canvas.before:
				rgba = scheme.getColour("panel_bg")
				Color(rgba[0], rgba[1], rgba[2], rgba[3])  # set the colour to red
				panel.canvas.before.add(Rectangle(pos=panel.pos, size=panel.size))  # set the colour to red
				panel.canvas.ask_update()

				#panel.rect = Rectangle(pos=panel.pos, size=panel.size)
			
		#for button in self.buttons:
		#	colour = scheme.getColour("button_bg")
		#	button.color = scheme.getColour("button_text")
		#	with button.canvas.before:
		#		Color(colour[0], colour[1], colour[2], colour[3])
		#		button.canvas.before.add(Rectangle(pos=button.pos, size=button.size))
		#		button.canvas.ask_update()
		
		for tree_label in self.tree_labels:
			tree_label.background_color = scheme.getColour("tree_label_bg")
			tree_label.color = scheme.getColour("tree_label_text")
		


	def convertToColor(self, colour_data):
		return Color(colour_data[0], colour_data[1], colour_data[2], colour_data[3])
		
	def addColourScheme(self, scheme_id, scheme):
		self.colour_schemes[scheme_id] = scheme

	def getCurrentSchemeId(self):
		return self.current_scheme_id
		
	def getCurrentColourScheme(self):
		return self.colour_schemes.get(self.current_scheme_id)


	## COLLECT COMPONENTS
	

	def loadComponents(self, widget):
		for child in widget.children:
			self.loadComponents(child)
			
			if hasattr(child, 'name'):
				if 'tree_label' in child.name:
					print "Loaded tree label ["+str(child)+"] into the colour manager"
					self.addTreeLabel(child)
					
				if 'button' in child.name:
					print "Loaded button ["+str(child)+"] into the colour manager"
					self.addButton(child)
					
				if 'panel' in child.name or 'model_edit' == child.name:
					print "Loaded panel ["+str(child)+"] into the colour manager"
					self.addPanel(child)

      
	## ADD COMPONENTS
	
	def addTextInput(self, textinput):
		self.textinputs.append(textinput)
		
	def addPanel(self, panel):
		self.panels.append(panel)
		with panel.canvas.before:
			color = None
			for I in panel.canvas.before.get_group(None):
				print "Instruction: " + str(I)
				if type(I) is Color:
					color = [I.r, I.g, I.b, I.a]
					break
			print "Saving canvas bg color: " + str(color)
		
	def addButton(self, button):
		self.buttons.append(button)
		
		bg_colour = ()
		
		try:
			bg_colour = button.background_color
		except:
			try:
				with button.canvas.before:
					color = None
					for I in panel.canvas.before.get_group(None):
						print "Instruction: " + str(I)
						if type(I) is Color:
							color = [I.r, I.g, I.b, I.a]
							break
					print "Saving canvas bg color: " + str(color)
					bg_colour = color
			except:
				print "Could not find colour for button ["+str(button)+"]"
				bg_colour = [1, 1, 1, 1]
	
		
	def addTreeLabel(self, tree_label):
		self.tree_labels.append(tree_label)
		
	## TREE LABELS
	def setTreeLabelColour(self, tree_node, button, type_of_button, info=None):
		if type_of_button == "select_parameter_button":
			if button.selectable:
				button.background_color = [0.31, 0.5, 0.31, 0.2]
				tree_node.even_color = [0.31, 0.5, 0.31, 0.14]
				tree_node.odd_color = [0.31, 0.5, 0.31, 0.14]
				tree_node.color_selected = [0, 0.7, 0, 0.7]
			else:
				button.background_color = [0.15, 0.15, 0.15, 0.1]
				tree_node.even_color = [0.15, 0.15, 0.15, 0.04]
				tree_node.odd_color = [0.15, 0.15, 0.15, 0.04]	
				tree_node.color_selected = [0.2, 0, 0, 0.5]
				
		if type_of_button == "model_button":
			if info in self.simbiotics.valid_modules:
				button.color = self.getCurrentColourScheme().getColour("tree_label_text")
				button.background_color = self.getCurrentColourScheme().getColour("tree_label_bg")
				button.has_context_menu = True;
			else:
				button.color = self.getCurrentColourScheme().getColour("tree_label_text")
				button.background_color = self.getCurrentColourScheme().getColour("tree_label_bg")	
				button.has_context_menu = False
			tree_node.even_color = [0.45 - (tree_node.level/10), 0.2, 0.55, 0.1]
			tree_node.odd_color = [0.45 - (tree_node.level/10), 0.2, 0.55, 0.1]
	
		if type_of_button == "model_edit_tree":
			button.background_color = [0.05, 0.05, 0.05 + (float(tree_node.level)/5), 0.05]
			tree_node.even_color = [0.15 + (tree_node.level/5), 0.1, 0.15, 0.04]
			tree_node.odd_color = [0.15 + (tree_node.level/5), 0.1, 0.15, 0.04]
			
		if type_of_button == "add_module_popup":
			button.background_color = [0.1, 0.09 + (float(tree_node.level)/20), 0.09, 0.05]
			tree_node.even_color = [0.12 - (tree_node.level/10), 0.1, 0.09, 0.02]
			tree_node.odd_color = [0.12 - (tree_node.level/10), 0.1, 0.09, 0.02]
			
		if type_of_button == "simbiotics":
			button.background_color = [0.05, 0.05, 0.05 + (float(tree_node.level)/5), 0.05]
			tree_node.even_color = [0.15 + (tree_node.level/5), 0.1, 0.15, 0.04]
			tree_node.odd_color = [0.15 + (tree_node.level/5), 0.1, 0.15, 0.04]
