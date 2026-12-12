import CoreGraphics
import Foundation
import ImageIO
import RealityKit

/// Reads a binary glTF file into RealityKit, which has no importer of its own.
///
/// This lets the app use the very files that the Android app ships. It covers what those files use:
/// a tree of named nodes, triangle meshes with normals and texture coordinates, one colour texture
/// per material, see-through materials and unlit ones.
struct GLBModel {
    enum Problem: Error {
        case notGLB
        case unsupported(String)
    }

    private let document: Document
    private let binary: Data

    init(data: Data) throws {
        // 12 bytes of header, then chunks: 4 bytes of length, 4 of type, and the content.
        guard data.count > 20, data.prefix(4) == Data("glTF".utf8) else { throw Problem.notGLB }
        let jsonLength = Int(data.load(UInt32.self, at: 12))
        let binaryStart = 20 + jsonLength + 8
        guard data.count > binaryStart else { throw Problem.notGLB }
        document = try JSONDecoder().decode(Document.self, from: data[20..<(20 + jsonLength)])
        binary = Data(data[binaryStart...])
    }

    /// The model, with one child entity per glTF node.
    @MainActor
    func makeEntity() async throws -> Entity {
        var materials: [any Material] = []
        for material in document.materials { materials.append(try await make(material)) }

        let root = Entity()
        for index in document.scenes[document.scene].nodes {
            root.addChild(try await makeNode(index, materials))
        }
        return root
    }

    @MainActor
    private func makeNode(_ index: Int, _ materials: [any Material]) async throws -> Entity {
        let node = document.nodes[index]
        let entity = Entity()
        entity.name = node.name
        if let mesh = node.mesh {
            let primitives = document.meshes[mesh].primitives
            let resource = try await makeMesh(primitives)
            entity.components.set(
                ModelComponent(mesh: resource, materials: primitives.map { materials[$0.material] })
            )
        }
        for child in node.children ?? [] { entity.addChild(try await makeNode(child, materials)) }
        return entity
    }

    /// Runs off the main actor: there are thousands of numbers to unpack.
    private func makeMesh(_ primitives: [Document.Primitive]) async throws -> MeshResource {
        let descriptors = try primitives.enumerated().map { slot, primitive in
            var descriptor = MeshDescriptor()
            descriptor.positions = MeshBuffer(try vectors(primitive.attributes.POSITION))
            descriptor.normals = MeshBuffer(try vectors(primitive.attributes.NORMAL))
            // glTF counts texture rows from the top, RealityKit from the bottom.
            descriptor.textureCoordinates = MeshBuffer(
                try floats(primitive.attributes.TEXCOORD_0, perItem: 2).map { [$0[0], 1 - $0[1]] }
            )
            descriptor.primitives = .triangles(try indices(primitive.indices))
            descriptor.materials = .allFaces(UInt32(slot))
            return descriptor
        }
        return try await MeshResource(from: descriptors)
    }

    @MainActor
    private func make(_ material: Document.Material) async throws -> any Material {
        let surface = material.pbrMetallicRoughness
        let source = document.textures[surface.baseColorTexture.index].source
        let texture = MaterialParameters.Texture(
            try await TextureResource(image: image(source), options: .init(semantic: .color))
        )

        if material.extensions?.KHR_materials_unlit != nil {
            // A sky should look the way it was painted, whatever the light in the scene.
            var unlit = UnlitMaterial(applyPostProcessToneMap: false)
            unlit.color = .init(texture: texture)
            return unlit
        }
        var lit = PhysicallyBasedMaterial()
        lit.baseColor = .init(texture: texture)
        lit.roughness = .init(floatLiteral: surface.roughnessFactor)
        lit.metallic = .init(floatLiteral: surface.metallicFactor)
        if material.alphaMode == "BLEND" { lit.blending = .transparent(opacity: .init(texture: texture)) }
        if material.doubleSided == true { lit.faceCulling = .none }
        return lit
    }

    private func image(_ index: Int) throws -> CGImage {
        guard let source = CGImageSourceCreateWithData(bytes(document.images[index].bufferView) as CFData, nil),
              let image = CGImageSourceCreateImageAtIndex(source, 0, nil)
        else { throw Problem.unsupported("image \(index)") }
        return image
    }

    private func vectors(_ accessor: Int) throws -> [SIMD3<Float>] {
        try floats(accessor, perItem: 3).map { [$0[0], $0[1], $0[2]] }
    }

    private func floats(_ index: Int, perItem: Int) throws -> [[Float]] {
        let accessor = document.accessors[index]
        guard accessor.componentType == 5126 else { throw Problem.unsupported("numbers in \(index)") }
        let data = bytes(accessor.bufferView)
        return (0..<accessor.count).map { item in
            (0..<perItem).map { data.load(Float.self, at: (item * perItem + $0) * 4) }
        }
    }

    private func indices(_ index: Int) throws -> [UInt32] {
        let accessor = document.accessors[index]
        let data = bytes(accessor.bufferView)
        return switch accessor.componentType {
        case 5123: (0..<accessor.count).map { UInt32(data.load(UInt16.self, at: $0 * 2)) }
        case 5125: (0..<accessor.count).map { data.load(UInt32.self, at: $0 * 4) }
        default: throw Problem.unsupported("indices in \(index)")
        }
    }

    private func bytes(_ view: Int) -> Data {
        let view = document.bufferViews[view]
        let start = view.byteOffset ?? 0
        return Data(binary[start..<(start + view.byteLength)])
    }
}

extension Data {
    /// glTF stores numbers with the smallest byte first, like every Apple device does.
    fileprivate func load<T: BitwiseCopyable>(_ type: T.Type, at offset: Int) -> T {
        withUnsafeBytes { $0.loadUnaligned(fromByteOffset: offset, as: type) }
    }
}

/// The parts of the glTF JSON that the models use, with the names the format gives them.
private struct Document: Decodable {
    let scene: Int
    let scenes: [Scene]
    let nodes: [Node]
    let meshes: [Mesh]
    let materials: [Material]
    let textures: [Texture]
    let images: [Image]
    let accessors: [Accessor]
    let bufferViews: [BufferView]

    struct Scene: Decodable { let nodes: [Int] }
    struct Node: Decodable { let name: String; let mesh: Int?; let children: [Int]? }
    struct Mesh: Decodable { let primitives: [Primitive] }
    struct Primitive: Decodable { let attributes: Attributes; let indices: Int; let material: Int }
    struct Attributes: Decodable { let POSITION: Int; let NORMAL: Int; let TEXCOORD_0: Int }
    struct Texture: Decodable { let source: Int }
    struct Image: Decodable { let bufferView: Int }
    struct Accessor: Decodable { let bufferView: Int; let componentType: Int; let count: Int }
    struct BufferView: Decodable { let byteOffset: Int?; let byteLength: Int }

    struct Material: Decodable {
        let pbrMetallicRoughness: Surface
        let alphaMode: String?
        let doubleSided: Bool?
        let extensions: Extensions?
    }
    struct Surface: Decodable {
        let baseColorTexture: TextureReference
        let metallicFactor: Float
        let roughnessFactor: Float
    }
    struct TextureReference: Decodable { let index: Int }
    struct Extensions: Decodable { let KHR_materials_unlit: Empty? }
    struct Empty: Decodable {}
}
