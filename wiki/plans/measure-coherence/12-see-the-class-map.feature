# Source: wiki/plans/measure-coherence/12-see-the-class-map.md
# Provenance: specification (maintainer request: an SVG of class usage inside package boxes, zoomable, konnek.tech CSS)
# Binding: none -- xunit-with-annotations; a test pins a scenario by naming its title
Feature: See which classes use which, inside their packages, on one zoomable picture

  # Colours: class green #3db87a, interface blue #3b82f6, package yellows #fef9e7 to #fcd34d by depth, usage lines slate at 28% opacity.

  # ---- what the picture holds ----

  Scenario: A class is a green circle and an interface a blue circle inside the yellow box of its package
    Given Mira's repository has the class orders.OrderService and the interface orders.OrderRepository
    When she runs measure
    Then graph.svg shows a green circle and a blue circle inside one yellow box labelled "orders"

  Scenario: A class is labelled with the capital letters of its name and an interface with its name
    Given the classes OrderService, URLParser and lower and the interface OrderRepository
    When Mira runs measure
    Then the class map labels them "OS", "URLP", "l" and "OrderRepository"

  Scenario: Annotations count as interfaces and enums and records as classes
    Given an interface, an annotation type, a class, an enum and a record
    When Mira runs measure
    Then the interface and the annotation type are blue circles and the class, enum and record green ones

  Scenario: A use between two classes is a line, drawn once per direction and never to itself
    Given A uses B, B uses A and A uses itself, and A imports an external library
    When Mira runs measure
    Then the class map holds the usages A to B and B to A and no other

  Scenario: A package inside another package is a box inside its box, named relative to it
    Given the packages com.example.orders and com.example.orders.mail both declare classes
    When Mira runs measure
    Then the box "mail" lies inside the box "com.example.orders"

  Scenario: No two circles overlap and every circle stays inside its package box
    Given a repository of 40 classes in 6 packages that use each other
    When Mira runs measure
    Then no two circles overlap, no two sibling boxes overlap, and every circle lies inside its box

  Scenario: The same code gives the same class map
    When Mira runs measure twice on the same commit
    Then both class maps place every circle and box at the same position

  Scenario: A picture of a thousand classes is written within seconds
    Given a repository of 1000 classes
    When Mira runs measure
    Then graph.svg is a well-formed SVG with 1000 class circles, written within a few seconds

  # ---- the page ----

  Scenario: index.html shows the class map in a viewer that zooms and pans
    Given 2 classes and 2 interfaces in 2 packages, with 3 usages between them
    When Mira runs measure and opens index.html
    Then the "Class map" section shows graph.svg with the alt text "Class map: 2 classes, 2 interfaces, 2 packages, 3 usages"
    And it has the buttons "+", "-" and "Reset"

  Scenario: Every report page uses the konnek.tech stylesheet
    When Mira runs measure, history and validate
    Then index.html, history.html and validation.html each link coherence.css next to them
    And coherence.css uses the indigo #2e3a8c, the coral #ff7a59 and the fonts Space Grotesk and Outfit, loading nothing

  Scenario: Every report page credits konnek in its header and its footer
    When Mira runs measure, history and validate
    Then index.html, history.html and validation.html each carry "made by konnek.de with love, published on konnek.tech" in a header and in a footer
    And "konnek.de" links to "https://konnek.de" and "konnek.tech" to "https://konnek.tech"

  # ---- files ----

  Scenario: measure writes graph.svg and coherence.css with its reports and replaces them on the next run
    Given Mira ran measure once
    When she runs measure again
    Then report.json, index.html, graph.svg and coherence.css are replaced

  Scenario: An output folder that cannot be written is refused and leaves no class map
    Given the output folder cannot be written
    When Mira runs measure
    Then measure exits with code 5
    And neither graph.svg nor coherence.css is written

  Scenario: The Maven report goal writes the class map next to its report
    When Mira runs the report goal of the Maven plugin
    Then target/coherence holds graph.svg and coherence.css next to index.html
