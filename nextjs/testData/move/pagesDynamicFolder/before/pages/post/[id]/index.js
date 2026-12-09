import Link from 'next/link'

export default function Post() {
  return (
    <Link href="/post/[id]/[comment]">First comment</Link>
  )
}
